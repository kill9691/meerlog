package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.monitor.collector.Heartbeat.LogFormatStatus;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

class HeartbeatSenderTest {

  private static final String TOKEN = "secret-token";
  private static final int ACCEPTED = 204;
  private static final int OK = 200;
  private static final Duration READER_WAIT = Duration.ofSeconds(5);
  private static final Pattern ORDER_APP =
      Pattern.compile(
          "\\{\"name\":\"order\",\"logStatus\":\"OK\","
              + "\"lastLogAt\":\"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z\","
              + "\"health\":null,\"logFormatStatus\":\"AUTO\",\"formats\":\\[\\]}");

  @TempDir Path logDir;

  private record Reply(int status, String body) {}

  private final Queue<Reply> replies = new ConcurrentLinkedQueue<>();
  private final List<String> bodies = new CopyOnWriteArrayList<>();
  private final List<String> authorizations = new CopyOnWriteArrayList<>();
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(HeartbeatSender.class);
  private final AppLogFormats logFormats = new AppLogFormats(ParsedLogs.NOW);
  private HttpServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/api/collectors/heartbeat", this::respond);
    server.start();
    logs.start();
    logger.addAppender(logs);
  }

  @AfterEach
  void tearDown() {
    logger.detachAppender(logs);
    server.stop(0);
  }

  @Test
  void 앱_상태를_계약된_JSON으로_보낸다() throws IOException {
    Files.createDirectories(logDir.resolve("order"));
    Files.createFile(logDir.resolve("order/app.log"));
    Files.createDirectories(logDir.resolve("shop"));
    final AppStatusTracker tracker = new AppStatusTracker(logFormats);
    tracker.linesRead("order");

    sender(tracker, "").beat();

    assertEquals(List.of("Bearer " + TOKEN), authorizations);
    final String body = bodies.getFirst();
    assertTrue(body.startsWith("{\"host\":\"host\",\"apps\":["), body);
    assertTrue(ORDER_APP.matcher(body).find(), body);
    assertTrue(
        body.contains(
            "{\"name\":\"shop\",\"logStatus\":\"NO_FILE\",\"lastLogAt\":null,\"health\":null,"
                + "\"logFormatStatus\":\"AUTO\",\"formats\":[]}"),
        body);
  }

  @Test
  void 헬스_체크_주소만_있는_앱은_NO_DIR와_헬스_결과로_보낸다() {
    sender(new AppStatusTracker(logFormats), "billing=http://127.0.0.1:1/").beat();

    assertEquals(
        "{\"host\":\"host\",\"apps\":[{\"name\":\"billing\",\"logStatus\":\"NO_DIR\","
            + "\"lastLogAt\":null,\"health\":\"DOWN\",\"logFormatStatus\":\"AUTO\","
            + "\"formats\":[]}]}",
        bodies.getFirst());
  }

  @Test
  void 계속_실패해도_경고는_한_번만_남기고_다시_되면_알린다() {
    replies.addAll(List.of(new Reply(500, ""), new Reply(401, ""), new Reply(503, "")));
    final HeartbeatSender sender = sender(new AppStatusTracker(logFormats), "");

    for (int i = 0; i < 4; i++) {
      sender.beat();
    }

    final List<String> warnings =
        logs.list.stream()
            .filter(event -> event.getLevel() == Level.WARN)
            .map(ILoggingEvent::getFormattedMessage)
            .toList();
    assertEquals(2, warnings.size(), warnings::toString);
    assertTrue(warnings.getFirst().contains("다음 주기"));
    assertEquals(4, bodies.size());
  }

  @Test
  void 이름이_긴_앱을_빼고_이름순_200개까지만_보내며_경고는_한_번만_남긴다() throws IOException {
    for (int i = 0; i < 205; i++) {
      Files.createDirectories(logDir.resolve("app-%03d".formatted(i)));
    }
    Files.createDirectories(logDir.resolve("a" + "x".repeat(100)));
    final HeartbeatSender sender = sender(new AppStatusTracker(logFormats), "");

    sender.beat();
    sender.beat();

    final String body = bodies.getFirst();
    assertEquals(200, body.split("\\{\"name\":", -1).length - 1);
    assertTrue(body.contains("\"app-000\""), body);
    assertTrue(body.contains("\"app-199\""), body);
    assertFalse(body.contains("\"app-200\""), body);
    assertFalse(body.contains("x".repeat(100)), body);
    final long warnings =
        logs.list.stream().filter(event -> event.getLevel() == Level.WARN).count();
    assertEquals(1, warnings);
  }

  @Test
  void 응답의_앱별_형식을_적용하고_빠진_앱과_빈_본문은_자동_감지로_돌린다() throws IOException {
    Files.createDirectories(logDir.resolve("order"));
    Files.createDirectories(logDir.resolve("shop"));
    final AppStatusTracker tracker = new AppStatusTracker(logFormats);
    final HeartbeatSender sender = sender(tracker, "");
    replies.add(
        new Reply(
            OK,
            "{\"apps\":[{\"name\":\"order\",\"logFormat\":\"{level} {message}\"},"
                + "{\"name\":\"shop\",\"logFormat\":\"{nope}\"},"
                + "{\"name\":\"blank\",\"logFormat\":\"  \"}]}"));
    replies.add(
        new Reply(OK, "{\"apps\":[{\"name\":\"order\",\"logFormat\":\"{level} {message}\"}]}"));

    sender.beat();
    final long firstVersion = logFormats.select("order").version();
    assertEquals(LogFormatStatus.APPLIED, logFormats.status("order"));
    assertEquals(LogFormatStatus.INVALID, logFormats.status("shop"));
    assertEquals(LogFormatStatus.AUTO, logFormats.status("blank"));

    sender.beat();
    assertEquals(firstVersion, logFormats.select("order").version());
    assertEquals(LogFormatStatus.AUTO, logFormats.status("shop"));
    final String second = bodies.get(1);
    assertTrue(second.contains("\"name\":\"order\",\"logStatus\":\"NO_FILE\","), second);
    assertTrue(bodies.get(1).contains("\"logFormatStatus\":\"APPLIED\""), bodies.get(1));
    assertTrue(bodies.get(1).contains("\"logFormatStatus\":\"INVALID\""), bodies.get(1));

    sender.beat();
    assertEquals(LogFormatStatus.AUTO, logFormats.status("order"));
    assertEquals(AppLogFormats.AUTO_VERSION, logFormats.select("order").version());
  }

  @Test
  void 실패_응답이면_형식은_그대로_두고_첫_응답은_받은_것으로_본다() {
    replies.add(new Reply(OK, "{\"apps\":[{\"name\":\"order\",\"logFormat\":\"{message}\"}]}"));
    replies.add(new Reply(503, ""));
    replies.add(new Reply(OK, "not json"));
    final HeartbeatSender sender = sender(new AppStatusTracker(logFormats), "");

    sender.beat();
    sender.beat();
    sender.beat();

    assertEquals(LogFormatStatus.APPLIED, logFormats.status("order"));
  }

  @Test
  void 첫_응답의_형식은_읽기_대기가_풀리기_전에_적용된다() throws InterruptedException {
    replies.add(new Reply(OK, "{\"apps\":[{\"name\":\"order\",\"logFormat\":\"{message}\"}]}"));
    final List<Boolean> formatSeenOnRelease = new CopyOnWriteArrayList<>();
    final Thread reader =
        Thread.ofPlatform()
            .start(
                () -> {
                  try {
                    logFormats.awaitFirstResponse();
                    formatSeenOnRelease.add(logFormats.select("order").format().isPresent());
                  } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                  }
                });

    sender(new AppStatusTracker(logFormats), "").beat();
    reader.join(READER_WAIT.toMillis());

    assertEquals(List.of(true), formatSeenOnRelease);
  }

  @Test
  void 신호_작업에서_Error가_나도_주기는_유지된다() {
    final HealthChecker failing =
        new HealthChecker() {
          @Override
          Map<String, Heartbeat.Health> checkAll(final Map<String, String> urls) {
            throw new StackOverflowError("boom");
          }
        };
    final String url = "http://localhost:" + server.getAddress().getPort();
    final HeartbeatSender sender =
        new HeartbeatSender(
            new CollectorProperties(
                url, TOKEN, "host", logDir.toString(), StandardCharsets.UTF_8, "", ""),
            new AppStatusTracker(logFormats),
            failing,
            logFormats,
            RestClient.builder());

    sender.beat();

    assertTrue(
        logs.list.stream().anyMatch(event -> event.getFormattedMessage().contains("다음 주기")));
  }

  @Test
  void 오류_응답도_첫_응답으로_보고_읽기_대기를_푼다() {
    replies.add(new Reply(400, "{}"));
    final HeartbeatSender sender = sender(new AppStatusTracker(logFormats), "");
    assertFalse(logFormats.hasResponded());

    sender.beat();

    assertTrue(logFormats.hasResponded());
  }

  @Test
  void 서버에_닿지_못하면_읽기_대기를_풀지_않고_형식도_그대로() {
    logFormats.apply(Map.of("order", "{message}"));
    final HeartbeatSender sender = sender(new AppStatusTracker(logFormats), "");
    server.stop(0);

    sender.beat();

    assertFalse(logFormats.hasResponded());
    assertEquals(LogFormatStatus.APPLIED, logFormats.status("order"));
  }

  private HeartbeatSender sender(final AppStatusTracker tracker, final String healthUrls) {
    final String url = "http://localhost:" + server.getAddress().getPort();
    final CollectorProperties properties =
        new CollectorProperties(
            url, TOKEN, "host", logDir.toString(), StandardCharsets.UTF_8, healthUrls, "");
    return new HeartbeatSender(
        properties, tracker, new HealthChecker(), logFormats, RestClient.builder());
  }

  private void respond(final HttpExchange exchange) throws IOException {
    bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
    Reply reply = replies.poll();
    if (reply == null) {
      reply = new Reply(ACCEPTED, "");
    }
    if (reply.body().isEmpty()) {
      exchange.sendResponseHeaders(reply.status(), -1);
    } else {
      final byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(reply.status(), body.length);
      exchange.getResponseBody().write(body);
    }
    exchange.close();
  }
}
