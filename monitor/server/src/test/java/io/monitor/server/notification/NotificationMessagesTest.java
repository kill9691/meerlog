package io.monitor.server.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationMessagesTest {

  private static final String URL = "https://meerlog.example.com";
  private static final NotificationEvent.Issue NEW_ISSUE =
      new NotificationEvent.Issue(
          false,
          12,
          "order-service",
          "NullPointerException: coupon",
          "com.example.order.OrderService.applyCoupon",
          "web-01");

  @Test
  void 새_이슈() {
    assertEquals(
        """
        [Meerlog] 새 이슈 · order-service
        NullPointerException: coupon
        위치: com.example.order.OrderService.applyCoupon
        호스트: web-01
        https://meerlog.example.com/issues/12""",
        NotificationMessages.text(NEW_ISSUE, "ko", URL));
    assertEquals(
        """
        [Meerlog] New issue · order-service
        NullPointerException: coupon
        Location: com.example.order.OrderService.applyCoupon
        Hosts: web-01""",
        NotificationMessages.text(NEW_ISSUE, "en", null));
  }

  @Test
  void 이슈_재발() {
    final NotificationEvent.Issue reopened =
        new NotificationEvent.Issue(true, 12, "order-service", "Boom", null, "web-01");
    assertEquals(
        """
        [Meerlog] Issue reopened · order-service
        Boom
        Hosts: web-01""",
        NotificationMessages.text(reopened, "en", null));
    assertTrue(NotificationMessages.text(reopened, "ko", null).startsWith("[Meerlog] 이슈 재발"));
  }

  @Test
  void 수집기() {
    final NotificationEvent.Collector down =
        new NotificationEvent.Collector(
            false, 3, "web-01", Instant.parse("2026-12-09T10:05:42Z"));
    assertEquals(
        """
        [Meerlog] 수집기 끊김 · web-01 (마지막 신호 2026-12-09 10:05 UTC)
        https://meerlog.example.com/collectors/3""",
        NotificationMessages.text(down, "ko", URL));
    assertEquals(
        "[Meerlog] Collector disconnected · web-01 (last heartbeat 2026-12-09 10:05 UTC)",
        NotificationMessages.text(down, "en", null));
    assertEquals(
        "[Meerlog] 수집기 복구 · web-01",
        NotificationMessages.text(
            new NotificationEvent.Collector(true, 3, "web-01", null), "ko", null));
    assertEquals(
        "[Meerlog] Collector back online · web-01",
        NotificationMessages.text(
            new NotificationEvent.Collector(true, 3, "web-01", null), "en", null));
  }

  @Test
  void 앱() {
    assertEquals(
        """
        [Meerlog] 앱 이상 · web-01 / order-service (헬스 체크 실패)
        https://meerlog.example.com/collectors/3""",
        NotificationMessages.text(
            new NotificationEvent.App(
                false,
                3,
                "web-01",
                "order-service",
                NotificationEvent.DownReason.HEALTH_CHECK_FAILED),
            "ko",
            URL));
    assertEquals(
        "[Meerlog] App down · web-01 / order-service (no log file)",
        NotificationMessages.text(
            new NotificationEvent.App(
                false, 3, "web-01", "order-service", NotificationEvent.DownReason.NO_LOG_FILE),
            "en",
            null));
    assertEquals(
        "[Meerlog] App recovered · web-01 / order-service",
        NotificationMessages.text(
            new NotificationEvent.App(true, 3, "web-01", "order-service", null), "en", null));
  }

  @Test
  void 테스트() {
    assertEquals("[Meerlog] 테스트 알림입니다", NotificationMessages.test("ko"));
    assertEquals("[Meerlog] Test notification", NotificationMessages.test("en"));
  }

  @Test
  void 생략한_건수를_끝에_붙이고_1500자로_자른다() {
    assertEquals("a\n(+3건 생략)", NotificationMessages.withSkipped("a", 3, "ko"));
    assertEquals("a\n(+1 more skipped)", NotificationMessages.withSkipped("a", 1, "en"));
    assertEquals("a", NotificationMessages.withSkipped("a", 0, "en"));
    assertEquals(1500, NotificationMessages.withSkipped("a".repeat(2000), 0, "en").length());
    final String limited = NotificationMessages.withSkipped("a".repeat(2000), 12, "en");
    assertEquals(1500, limited.length());
    assertTrue(limited.endsWith("\n(+12 more skipped)"));
  }
}
