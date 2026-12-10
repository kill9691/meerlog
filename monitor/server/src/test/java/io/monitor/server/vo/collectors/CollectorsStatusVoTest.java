package io.monitor.server.vo.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.entity.CollectorHeartbeatAppEntity;
import io.monitor.server.entity.CollectorHeartbeatAppEntity.Health;
import io.monitor.server.entity.CollectorHeartbeatAppEntity.LogFormatStatus;
import io.monitor.server.entity.CollectorHeartbeatAppEntity.LogStatus;
import io.monitor.server.entity.CollectorHeartbeatEntity;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.AppStatus;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.CollectorStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CollectorsStatusVoTest {

  private static final Instant NOW = Instant.parse("2026-12-08T08:01:00Z");
  private static final Instant LAST_LOG = Instant.parse("2026-12-08T08:00:00Z");
  private static final String ORDER = "order-service";
  private static final CollectorEntity COLLECTOR =
      CollectorEntity.builder()
          .id(1L)
          .name("web-01")
          .apps(List.of(configured(ORDER), configured("payment-service")))
          .build();

  private static CollectorAppEntity configured(final String name) {
    return CollectorAppEntity.builder().name(name).logDir("/logs/" + name).build();
  }

  private static CollectorHeartbeatAppEntity reported(
      final String name, final LogStatus logStatus, final Health health) {
    return reported(name, logStatus, health, LAST_LOG);
  }

  private static CollectorHeartbeatAppEntity reported(
      final String name, final LogStatus logStatus, final Health health, final Instant lastLogAt) {
    return CollectorHeartbeatAppEntity.builder()
        .name(name)
        .logStatus(logStatus)
        .lastLogAt(lastLogAt)
        .health(health)
        .build();
  }

  private static CollectorHeartbeatEntity host(
      final String host, final long secondsAgo, final CollectorHeartbeatAppEntity... apps) {
    return CollectorHeartbeatEntity.builder()
        .collectorId(1L)
        .host(host)
        .receivedAt(NOW.minusSeconds(secondsAgo))
        .apps(List.of(apps))
        .build();
  }

  private static CollectorsStatusVo.Get.Collector status(
      final CollectorHeartbeatEntity... heartbeats) {
    return CollectorsStatusVo.Get.Collector.from(COLLECTOR, List.of(heartbeats), NOW);
  }

  private static CollectorsStatusVo.Get.App order(final CollectorsStatusVo.Get.Collector status) {
    return status.apps().stream().filter(app -> ORDER.equals(app.name())).findFirst().orElseThrow();
  }

  @Test
  void 신호가_없으면_NEVER고_앱은_UNKNOWN이다() {
    final CollectorsStatusVo.Get.Collector status = status();
    assertEquals(CollectorStatus.NEVER, status.status());
    assertNull(status.lastHeartbeatAt());
    assertEquals(List.of(ORDER, "payment-service"), names(status));
    status.apps().forEach(app -> assertEquals(AppStatus.UNKNOWN, app.status()));
    status.apps().forEach(app -> assertNull(app.logStatus()));
  }

  @ParameterizedTest
  @CsvSource({"0,ONLINE", "90,ONLINE", "91,OFFLINE", "3600,OFFLINE"})
  void 마지막_신호가_90초_이내면_ONLINE이다(final long secondsAgo, final CollectorStatus expected) {
    final CollectorsStatusVo.Get.Collector status = status(host("node-1", secondsAgo));
    assertEquals(expected, status.status());
    assertEquals(NOW.minusSeconds(secondsAgo), status.lastHeartbeatAt());
  }

  @ParameterizedTest
  @CsvSource({
    "OK,UP,OK",
    "OK,,OK",
    "OK,DOWN,DOWN",
    "NO_DIR,,DOWN",
    "NO_FILE,UP,DOWN",
    "READ_ERROR,UP,DOWN"
  })
  void 앱_상태는_로그_상태와_헬스_체크로_정한다(
      final LogStatus logStatus, final Health health, final AppStatus expected) {
    final CollectorsStatusVo.Get.App app =
        order(status(host("node-1", 10, reported(ORDER, logStatus, health))));
    assertEquals(expected, app.status());
    assertEquals(logStatus, app.logStatus());
    assertEquals(health, app.health());
    assertEquals(LAST_LOG, app.lastLogAt());
  }

  @Test
  void 호스트_하나라도_정상이면_OK고_정상_호스트_값을_보여준다() {
    final Instant newerLog = LAST_LOG.plusSeconds(30);
    final CollectorsStatusVo.Get.Collector status =
        status(
            host("node-2", 5, reported(ORDER, LogStatus.NO_FILE, null, newerLog)),
            host("node-1", 20, reported(ORDER, LogStatus.OK, Health.UP)));
    final CollectorsStatusVo.Get.App app = order(status);
    assertEquals(CollectorStatus.ONLINE, status.status());
    assertEquals(AppStatus.OK, app.status());
    assertEquals(LogStatus.OK, app.logStatus());
    assertEquals(Health.UP, app.health());
    assertEquals(newerLog, app.lastLogAt());
    assertEquals(NOW.minusSeconds(5), status.lastHeartbeatAt());
  }

  @Test
  void 모든_호스트가_비정상이면_DOWN이고_가장_최근_호스트_값을_보여준다() {
    final CollectorsStatusVo.Get.App app =
        order(
            status(
                host("node-1", 30, reported(ORDER, LogStatus.OK, Health.DOWN)),
                host("node-2", 5, reported(ORDER, LogStatus.NO_DIR, null))));
    assertEquals(AppStatus.DOWN, app.status());
    assertEquals(LogStatus.NO_DIR, app.logStatus());
    assertNull(app.health());
  }

  @Test
  void 신호가_90초_넘은_호스트는_계산에서_빠진다() {
    final CollectorsStatusVo.Get.Collector status =
        status(
            host("node-1", 200, reported(ORDER, LogStatus.OK, Health.UP)),
            host("node-2", 10, reported(ORDER, LogStatus.NO_FILE, null)));
    assertEquals(CollectorStatus.ONLINE, status.status());
    assertEquals(AppStatus.DOWN, order(status).status());
    assertEquals(LogStatus.NO_FILE, order(status).logStatus());
    assertEquals(NOW.minusSeconds(10), status.lastHeartbeatAt());
  }

  @Test
  void 모든_호스트가_90초_넘으면_OFFLINE이고_마지막_보고_값을_보여준다() {
    final CollectorsStatusVo.Get.Collector status =
        status(
            host("node-1", 300, reported(ORDER, LogStatus.OK, Health.UP)),
            host("node-2", 100, reported(ORDER, LogStatus.NO_DIR, Health.DOWN)));
    assertEquals(CollectorStatus.OFFLINE, status.status());
    assertEquals(NOW.minusSeconds(100), status.lastHeartbeatAt());
    status.apps().forEach(app -> assertEquals(AppStatus.UNKNOWN, app.status()));
    assertEquals(LogStatus.OK, order(status).logStatus());
  }

  @Test
  void 설정_순서대로_나오고_신호에만_있는_앱은_뒤에_붙는다() {
    final CollectorsStatusVo.Get.Collector status =
        status(
            host(
                "node-1",
                10,
                reported("extra-b", LogStatus.OK, null),
                reported("payment-service", LogStatus.OK, Health.UP),
                reported("extra-a", LogStatus.NO_FILE, null)),
            host("node-2", 20, reported("extra-c", LogStatus.OK, null)));
    assertEquals(
        List.of(ORDER, "payment-service", "extra-b", "extra-a", "extra-c"), names(status));
    assertEquals(
        List.of(AppStatus.UNKNOWN, AppStatus.OK, AppStatus.OK, AppStatus.DOWN, AppStatus.OK),
        status.apps().stream().map(CollectorsStatusVo.Get.App::status).toList());
  }

  @Test
  void 응답_JSON_필드는_계약과_같다() {
    final JsonNode json =
        JsonMapper.shared()
            .valueToTree(status(host("node-1", 30, reported(ORDER, LogStatus.OK, Health.UP))));
    assertEquals(1L, json.get("id").asLong());
    assertEquals("web-01", json.get("name").asString());
    assertEquals("ONLINE", json.get("status").asString());
    assertEquals("2026-12-08T08:00:30Z", json.get("lastHeartbeatAt").asString());
    final JsonNode app = json.get("apps").get(0);
    assertEquals(ORDER, app.get("name").asString());
    assertEquals("OK", app.get("status").asString());
    assertEquals("OK", app.get("logStatus").asString());
    assertEquals("UP", app.get("health").asString());
    assertEquals("2026-12-08T08:00:00Z", app.get("lastLogAt").asString());
    assertTrue(json.get("apps").get(1).get("health").isNull());
    assertTrue(app.get("logFormatStatus").isNull());
    assertEquals(0, app.get("formats").size());
    assertEquals(5, json.size());
    assertEquals(7, app.size());
  }

  private static CollectorHeartbeatAppEntity reportedFormat(
      final LogFormatStatus logFormatStatus, final List<String> formats) {
    return CollectorHeartbeatAppEntity.builder()
        .name(ORDER)
        .logStatus(LogStatus.OK)
        .lastLogAt(LAST_LOG)
        .health(Health.UP)
        .logFormatStatus(logFormatStatus)
        .formats(formats)
        .build();
  }

  private static CollectorsStatusVo.Get.App orderWithFormat(
      final CollectorHeartbeatEntity... heartbeats) {
    final CollectorEntity collector =
        CollectorEntity.builder()
            .id(1L)
            .name("web-01")
            .apps(
                List.of(
                    CollectorAppEntity.builder()
                        .name(ORDER)
                        .logDir("/logs/" + ORDER)
                        .logFormat("{time} {level} {message}")
                        .build()))
            .build();
    return order(CollectorsStatusVo.Get.Collector.from(collector, List.of(heartbeats), NOW));
  }

  @Test
  void 형식_상태와_계열은_보여줄_신호의_값이다() {
    final CollectorsStatusVo.Get.App app =
        orderWithFormat(
            host("node-1", 10, reportedFormat(LogFormatStatus.NO_MATCH, List.of("CUSTOM"))));
    assertEquals(CollectorsStatusVo.Get.LogFormatStatus.NO_MATCH, app.logFormatStatus());
    assertEquals(List.of("CUSTOM"), app.formats());
  }

  @Test
  void 형식이_있는데_상태를_보고하지_않는_수집기는_OUTDATED다() {
    final CollectorsStatusVo.Get.App app =
        orderWithFormat(host("node-1", 10, reported(ORDER, LogStatus.OK, Health.UP)));
    assertEquals(CollectorsStatusVo.Get.LogFormatStatus.OUTDATED, app.logFormatStatus());
    assertEquals(List.of(), app.formats());
  }

  @Test
  void 형식이_없고_상태도_없으면_null이다() {
    final CollectorsStatusVo.Get.App app =
        order(status(host("node-1", 10, reported(ORDER, LogStatus.OK, Health.UP))));
    assertNull(app.logFormatStatus());
    final CollectorsStatusVo.Get.App auto =
        order(status(host("node-1", 10, reportedFormat(LogFormatStatus.AUTO, List.of("JVM")))));
    assertEquals(CollectorsStatusVo.Get.LogFormatStatus.AUTO, auto.logFormatStatus());
    assertEquals(List.of("JVM"), auto.formats());
  }

  @Test
  void 신호가_없으면_형식_상태는_null이다() {
    final CollectorsStatusVo.Get.App app = orderWithFormat();
    assertNull(app.logFormatStatus());
    assertEquals(List.of(), app.formats());
  }

  private static List<String> names(final CollectorsStatusVo.Get.Collector status) {
    return status.apps().stream().map(CollectorsStatusVo.Get.App::name).toList();
  }
}
