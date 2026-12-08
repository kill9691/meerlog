package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.monitor.collector.Heartbeat.Health;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HealthCheckerTest {

  private static final long SLOW_RESPONSE_MILLIS = 6_000;
  private static final Duration MAX_CHECK_TIME = Duration.ofSeconds(5);

  private final ExecutorService serverThreads = Executors.newCachedThreadPool();
  private HttpServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    respondWith("/ok", 200);
    respondWith("/unauthorized", 401);
    respondWith("/missing", 404);
    respondWith("/error", 500);
    respondWith("/unavailable", 503);
    server.createContext(
        "/redirect",
        exchange -> {
          exchange.getResponseHeaders().add("Location", "/error");
          exchange.sendResponseHeaders(302, -1);
          exchange.close();
        });
    server.createContext(
        "/slow",
        exchange -> {
          try {
            Thread.sleep(SLOW_RESPONSE_MILLIS);
          } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          exchange.sendResponseHeaders(200, -1);
          exchange.close();
        });
    server.setExecutor(serverThreads);
    server.start();
  }

  @AfterEach
  void tearDown() {
    server.stop(0);
    serverThreads.shutdownNow();
  }

  @Test
  void 응답_코드_500_미만이면_UP_그_외는_DOWN() throws IOException {
    final Map<String, String> urls = new LinkedHashMap<>();
    urls.put("ok", url("/ok"));
    urls.put("unauthorized", url("/unauthorized"));
    urls.put("missing", url("/missing"));
    urls.put("redirect", url("/redirect"));
    urls.put("error", url("/error"));
    urls.put("unavailable", url("/unavailable"));
    urls.put("slow", url("/slow"));
    urls.put("refused", "http://127.0.0.1:" + closedPort() + "/");
    urls.put("invalid", "not a url");

    final long start = System.nanoTime();
    final Map<String, Health> health = new HealthChecker().checkAll(urls);
    final Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

    final Map<String, Health> expected = new LinkedHashMap<>();
    expected.put("ok", Health.UP);
    expected.put("unauthorized", Health.UP);
    expected.put("missing", Health.UP);
    expected.put("redirect", Health.UP);
    expected.put("error", Health.DOWN);
    expected.put("unavailable", Health.DOWN);
    expected.put("slow", Health.DOWN);
    expected.put("refused", Health.DOWN);
    expected.put("invalid", Health.DOWN);
    assertEquals(expected, health);
    assertTrue(elapsed.compareTo(MAX_CHECK_TIME) < 0, elapsed::toString);
  }

  private void respondWith(final String path, final int status) {
    server.createContext(
        path,
        exchange -> {
          exchange.sendResponseHeaders(status, -1);
          exchange.close();
        });
  }

  private String url(final String path) {
    return "http://localhost:" + server.getAddress().getPort() + path;
  }

  private static int closedPort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      return socket.getLocalPort();
    }
  }
}
