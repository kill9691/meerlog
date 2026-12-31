package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

class LogSenderTest {

  private static final String TOKEN = "secret-token";
  private static final int ACCEPTED = 204;

  private final Queue<Integer> rejections = new ConcurrentLinkedQueue<>();
  private final List<Request> requests = new CopyOnWriteArrayList<>();
  private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
  private final Logger logger = (Logger) LoggerFactory.getLogger(LogSender.class);
  private HttpServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/api/logs", this::respond);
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
  void resendsSameLogsUntilTokenIsAccepted() throws InterruptedException {
    rejections.addAll(List.of(401, 403));
    final LogSender sender = sender(TOKEN);

    sender.sendUntilDelivered("app", List.of(event("first")));
    sender.sendUntilDelivered("app", List.of(event("second")));

    assertEquals(
        List.of(401, 403, ACCEPTED, ACCEPTED), requests.stream().map(Request::status).toList());
    final List<String> bodies = requests.stream().map(Request::body).toList();
    assertTrue(bodies.getFirst().contains("first"));
    assertEquals(bodies.get(0), bodies.get(1));
    assertEquals(bodies.get(0), bodies.get(2));
    assertTrue(bodies.get(3).contains("second"));
    assertFalse(bodies.get(3).contains("first"));
    assertTrue(requests.stream().allMatch(r -> ("Bearer " + TOKEN).equals(r.authorization())));

    final List<String> messages =
        logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    assertEquals(1, messages.stream().filter(m -> m.contains("SERVER_TOKEN")).count());
    assertTrue(messages.stream().noneMatch(m -> m.contains(TOKEN)));
  }

  @Test
  void sendsNoHeaderWithoutToken() throws InterruptedException {
    sender("").sendUntilDelivered("app", List.of(event("first")));

    assertNull(requests.getFirst().authorization());
  }

  @Test
  void hidesTokenInErrorAndToString() {
    final String invalidToken = TOKEN + "\n한글";

    final Exception e =
        assertThrows(IllegalArgumentException.class, () -> sender(invalidToken));

    assertFalse(e.toString().contains(TOKEN));
    assertFalse(properties(TOKEN).toString().contains(TOKEN));
  }

  private LogSender sender(final String token) {
    return new LogSender(properties(token), RestClient.builder());
  }

  private CollectorProperties properties(final String token) {
    final String url = "http://localhost:" + server.getAddress().getPort();
    return new CollectorProperties(url, token, "host", "logs", StandardCharsets.UTF_8, "", "");
  }

  private static LogEvent event(final String message) {
    return new LogEvent(Instant.EPOCH, "INFO", "logger", message);
  }

  private void respond(final HttpExchange exchange) throws IOException {
    final String body =
        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    final String authorization = exchange.getRequestHeaders().getFirst("Authorization");
    Integer status = rejections.poll();
    if (status == null) {
      status = ACCEPTED;
    }
    requests.add(new Request(status, authorization, body));
    exchange.sendResponseHeaders(status, -1);
    exchange.close();
  }

  private record Request(int status, String authorization, String body) {}
}
