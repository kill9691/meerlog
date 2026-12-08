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
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
  private static final Pattern ORDER_APP =
      Pattern.compile(
          "\\{\"name\":\"order\",\"logStatus\":\"OK\","
              + "\"lastLogAt\":\"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z\","
              + "\"health\":null}");

  @TempDir Path logDir;

  private final Queue<Integer> rejections = new ConcurrentLinkedQueue<>();
  private final List<String> bodies = new CopyOnWriteArrayList<>();
  private final List<String> authorizations = new CopyOnWriteArrayList<>();
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(HeartbeatSender.class);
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
    final AppStatusTracker tracker = new AppStatusTracker();
    tracker.linesRead("order");

    sender(tracker, "").beat();

    assertEquals(List.of("Bearer " + TOKEN), authorizations);
    final String body = bodies.getFirst();
    assertTrue(body.startsWith("{\"host\":\"host\",\"apps\":["), body);
    assertTrue(ORDER_APP.matcher(body).find(), body);
    assertTrue(
        body.contains(
            "{\"name\":\"shop\",\"logStatus\":\"NO_FILE\",\"lastLogAt\":null,\"health\":null}"),
        body);
  }

  @Test
  void 헬스_체크_주소만_있는_앱은_NO_DIR와_헬스_결과로_보낸다() {
    sender(new AppStatusTracker(), "billing=http://127.0.0.1:1/").beat();

    assertEquals(
        "{\"host\":\"host\",\"apps\":[{\"name\":\"billing\",\"logStatus\":\"NO_DIR\","
            + "\"lastLogAt\":null,\"health\":\"DOWN\"}]}",
        bodies.getFirst());
  }

  @Test
  void 계속_실패해도_경고는_한_번만_남기고_다시_되면_알린다() {
    rejections.addAll(List.of(500, 401, 503));
    final HeartbeatSender sender = sender(new AppStatusTracker(), "");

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
    final HeartbeatSender sender = sender(new AppStatusTracker(), "");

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

  private HeartbeatSender sender(final AppStatusTracker tracker, final String healthUrls) {
    final String url = "http://localhost:" + server.getAddress().getPort();
    final CollectorProperties properties =
        new CollectorProperties(
            url, TOKEN, "host", logDir.toString(), StandardCharsets.UTF_8, healthUrls);
    return new HeartbeatSender(properties, tracker, new HealthChecker(), RestClient.builder());
  }

  private void respond(final HttpExchange exchange) throws IOException {
    bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
    Integer status = rejections.poll();
    if (status == null) {
      status = ACCEPTED;
    }
    exchange.sendResponseHeaders(status, -1);
    exchange.close();
  }
}
