package io.monitor.server.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.monitor.server.NotificationProperties;
import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.entity.NotificationChannelEntity.Type;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NotificationSenderTest {

  private static final String BOT_TOKEN = "123456:ABC-def_ghijklmnopqrstuv";
  private static final String SLOW = "/slow";
  private static final long SLOW_MILLIS = 8000;
  private static final long LIMIT_MILLIS = 6000;
  private static final String TEXT = "[Meerlog] 새 이슈 · \"order\"\n줄";

  private final AtomicInteger status = new AtomicInteger(200);
  private final AtomicReference<String> path = new AtomicReference<>();
  private final AtomicReference<String> contentType = new AtomicReference<>();
  private final AtomicReference<String> body = new AtomicReference<>();
  private HttpServer server;
  private NotificationSender sender;

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          path.set(exchange.getRequestURI().getPath());
          if (exchange.getRequestURI().getPath().startsWith(SLOW)) {
            sleep();
          }
          contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
          body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          exchange.getResponseHeaders().add("Location", base() + "/moved");
          exchange.sendResponseHeaders(status.get(), -1);
          exchange.close();
        });
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
    sender = new NotificationSender(new NotificationProperties(base() + "/telegram"));
  }

  private static void sleep() {
    try {
      Thread.sleep(SLOW_MILLIS);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private String base() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  private NotificationChannelEntity webhook(final Type type) {
    return NotificationChannelEntity.builder().type(type).url(base() + "/hook/abcd").build();
  }

  @ParameterizedTest
  @CsvSource({"SLACK,text", "GOOGLE_CHAT,text", "DISCORD,content"})
  void 웹훅은_주소로_본문을_보낸다(final Type type, final String field) {
    final NotificationSender.Result result = sender.send(webhook(type), TEXT);
    assertTrue(result.success());
    assertNull(result.detail());
    assertEquals("/hook/abcd", path.get());
    assertEquals("application/json; charset=UTF-8", contentType.get());
    assertEquals("{\"" + field + "\":\"[Meerlog] 새 이슈 · \\\"order\\\"\\n줄\"}", body.get());
  }

  @Test
  void 텔레그램은_봇_주소로_chat_ID와_함께_보낸다() {
    final NotificationChannelEntity channel =
        NotificationChannelEntity.builder()
            .type(Type.TELEGRAM)
            .botToken(BOT_TOKEN)
            .chatId("-1001234567890")
            .build();
    assertTrue(sender.send(channel, "hi").success());
    assertEquals("/telegram/bot" + BOT_TOKEN + "/sendMessage", path.get());
    assertEquals(
        "{\"chat_id\":\"-1001234567890\",\"text\":\"hi\",\"disable_web_page_preview\":true}",
        body.get());
  }

  @ParameterizedTest
  @CsvSource({"404,HTTP 404", "500,HTTP 500", "302,HTTP 302"})
  void 실패하면_상태_코드만_알려주고_리다이렉트는_따라가지_않는다(final int code, final String detail) {
    status.set(code);
    final NotificationSender.Result result = sender.send(webhook(Type.SLACK), TEXT);
    assertFalse(result.success());
    assertEquals(detail, result.detail());
    assertEquals("/hook/abcd", path.get());
  }

  @Test
  void 연결과_응답을_합쳐_5초가_넘으면_timeout이다() {
    final NotificationChannelEntity channel =
        NotificationChannelEntity.builder().type(Type.SLACK).url(base() + SLOW).build();
    final long start = System.nanoTime();
    final NotificationSender.Result result = sender.send(channel, TEXT);
    final long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
    assertFalse(result.success());
    assertEquals("timeout", result.detail());
    assertTrue(elapsedMillis < LIMIT_MILLIS);
  }

  @Test
  void 접속하지_못하면_connection_failed다() throws IOException {
    final int closedPort;
    try (ServerSocket socket = new ServerSocket(0)) {
      closedPort = socket.getLocalPort();
    }
    final NotificationChannelEntity channel =
        NotificationChannelEntity.builder()
            .type(Type.SLACK)
            .url("http://localhost:" + closedPort + "/hook")
            .build();
    final NotificationSender.Result result = sender.send(channel, TEXT);
    assertFalse(result.success());
    assertEquals("connection failed", result.detail());
  }
}
