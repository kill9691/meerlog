package io.monitor.server.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.entity.CollectorHeartbeatAppEntity.Health;
import io.monitor.server.entity.CollectorHeartbeatAppEntity.LogStatus;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.App;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.AppStatus;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.Collector;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.CollectorStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NotificationStatusTrackerTest {

  private static final Instant LAST = Instant.parse("2026-12-09T10:05:00Z");
  private static final String ORDER = "order-service";

  private final NotificationStatusTracker tracker = new NotificationStatusTracker();

  private static Collector collector(final CollectorStatus status, final App... apps) {
    return new Collector(1, "web-01", status, LAST, List.of(apps));
  }

  private static App app(final AppStatus status) {
    return app(status, LogStatus.OK, Health.UP);
  }

  private static App app(final AppStatus status, final LogStatus logStatus, final Health health) {
    return new App(ORDER, status, logStatus, health, LAST, null, List.of());
  }

  @Test
  void 첫_비교는_기준값만_저장한다() {
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.OFFLINE))));
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.OFFLINE))));
  }

  @Test
  void 수집기_끊김과_복구() {
    tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK))));
    assertEquals(
        List.of(new NotificationEvent.Collector(false, 1, "web-01", LAST)),
        tracker.update(List.of(collector(CollectorStatus.OFFLINE, app(AppStatus.UNKNOWN)))));
    assertEquals(
        List.of(new NotificationEvent.Collector(true, 1, "web-01", LAST)),
        tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK)))));
  }

  @Test
  void 시작할_때_꺼져_있던_수집기는_켜져도_복구를_알리지_않는다() {
    tracker.update(List.of(collector(CollectorStatus.OFFLINE, app(AppStatus.UNKNOWN))));
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.OFFLINE))));
    assertEquals(
        List.of(),
        tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK)))));
    assertEquals(
        List.of(new NotificationEvent.Collector(false, 1, "web-01", LAST)),
        tracker.update(List.of(collector(CollectorStatus.OFFLINE, app(AppStatus.UNKNOWN)))));
    assertEquals(
        List.of(new NotificationEvent.Collector(true, 1, "web-01", LAST)),
        tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK)))));
  }

  @Test
  void 시작_후_꺼진_수집기는_복구를_알린다() {
    tracker.update(List.of(collector(CollectorStatus.NEVER)));
    tracker.update(List.of(collector(CollectorStatus.ONLINE)));
    tracker.update(List.of(collector(CollectorStatus.OFFLINE)));
    assertEquals(
        List.of(new NotificationEvent.Collector(true, 1, "web-01", LAST)),
        tracker.update(List.of(collector(CollectorStatus.ONLINE))));
  }

  @Test
  void NEVER_관련_변화는_알리지_않는다() {
    tracker.update(List.of(collector(CollectorStatus.NEVER)));
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.ONLINE))));
    tracker.update(List.of());
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.OFFLINE))));
  }

  @ParameterizedTest
  @CsvSource({
    "OK,DOWN,HEALTH_CHECK_FAILED",
    "NO_DIR,UP,LOG_FOLDER_MISSING",
    "NO_FILE,,NO_LOG_FILE",
    "READ_ERROR,UP,READ_ERROR"
  })
  void 앱_이상은_사유와_함께_알린다(
      final LogStatus logStatus, final Health health, final NotificationEvent.DownReason reason) {
    tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK))));
    assertEquals(
        List.of(new NotificationEvent.App(false, 1, "web-01", ORDER, reason)),
        tracker.update(
            List.of(
                collector(CollectorStatus.ONLINE, app(AppStatus.DOWN, logStatus, health)))));
    assertEquals(
        List.of(new NotificationEvent.App(true, 1, "web-01", ORDER, null)),
        tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK)))));
  }

  @Test
  void UNKNOWN_관련_변화는_알리지_않는다() {
    tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.UNKNOWN))));
    assertEquals(
        List.of(),
        tracker.update(
            List.of(
                collector(
                    CollectorStatus.ONLINE,
                    app(AppStatus.DOWN, LogStatus.NO_FILE, Health.UP)))));
    tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.UNKNOWN))));
    assertEquals(
        List.of(),
        tracker.update(List.of(collector(CollectorStatus.ONLINE, app(AppStatus.OK)))));
  }

  @Test
  void 삭제된_수집기는_잊는다() {
    tracker.update(List.of(collector(CollectorStatus.ONLINE)));
    tracker.update(List.of());
    assertEquals(List.of(), tracker.update(List.of(collector(CollectorStatus.OFFLINE))));
  }
}
