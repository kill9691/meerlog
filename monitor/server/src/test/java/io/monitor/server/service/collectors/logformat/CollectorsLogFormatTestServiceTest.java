package io.monitor.server.service.collectors.logformat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.dto.collectors.logformat.CollectorsLogFormatTestDto;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CollectorsLogFormatTestServiceTest {

  private static final long SMALL_STACK_BYTES = 128 * 1024;

  private static final CollectorsLogFormatTestService SERVICE =
      new CollectorsLogFormatTestService(
          Clock.fixed(Instant.parse("2026-12-09T05:00:00Z"), ZoneOffset.UTC));

  private static JsonNode test(
      final String logFormat, final String timeZone, final String... lines) {
    return JsonMapper.shared()
        .valueToTree(
            SERVICE.test(
                new CollectorsLogFormatTestDto.Post.Req(logFormat, timeZone, List.of(lines))));
  }

  @Test
  void 맞는_줄과_이어지는_줄을_계약_필드로_돌려준다() {
    final JsonNode res =
        test(
            "{time} [{level}] {logger} - {message}",
            "Asia/Seoul",
            "2026-12-09 14:00:00.123 [ERROR] orders - failed",
            "\tat a.B.c(B.java:1)");
    assertTrue(res.get("valid").asBoolean());
    assertTrue(res.get("problem").isNull());
    assertTrue(res.get("problemDetail").isNull());
    assertFalse(res.get("timedOut").asBoolean());
    assertEquals(5, res.size());
    final JsonNode start = res.get("results").get(0);
    assertTrue(start.get("start").asBoolean());
    assertEquals("2026-12-09T05:00:00.123Z", start.get("time").asString());
    assertEquals("ERROR", start.get("level").asString());
    assertEquals("orders", start.get("logger").asString());
    assertEquals("failed", start.get("message").asString());
    final JsonNode next = res.get("results").get(1);
    assertFalse(next.get("start").asBoolean());
    assertTrue(next.get("time").isNull());
    assertTrue(next.get("level").isNull());
    assertTrue(next.get("logger").isNull());
    assertTrue(next.get("message").isNull());
  }

  @Test
  void 시간대가_없으면_서버_시간대다() {
    final JsonNode res = test("{time} {message}", null, "2026-12-09T05:00:00Z hi");
    assertEquals("2026-12-09T05:00:00Z", res.get("results").get(0).get("time").asString());
  }

  @Test
  void 형식에_시각_등급_로거가_없으면_null_INFO_null이다() {
    final JsonNode line = test("{message}", "UTC", "hello").get("results").get(0);
    assertTrue(line.get("time").isNull());
    assertEquals("INFO", line.get("level").asString());
    assertTrue(line.get("logger").isNull());
  }

  @Test
  void 잘못된_형식은_문제_코드와_빈_결과다() {
    final JsonNode res = test("regex:(?<message>.*", "UTC", "x");
    assertFalse(res.get("valid").asBoolean());
    assertEquals("REGEX_INVALID", res.get("problem").asString());
    assertFalse(res.get("problemDetail").asString().isEmpty());
    assertEquals(0, res.get("results").size());
    assertTrue(test("{time}", "UTC", "x").get("problemDetail").isNull());
  }

  @Test
  void 스택을_넘는_정규식은_시작_줄이_아니고_timedOut이다() throws InterruptedException {
    final AtomicReference<JsonNode> result = new AtomicReference<>();
    final Thread thread =
        new Thread(
            null,
            () -> result.set(test("regex:(?<message>(?:a|b)*)", "UTC", "a".repeat(2000), "b")),
            "small-stack",
            SMALL_STACK_BYTES);
    thread.start();
    thread.join();
    final JsonNode res = result.get();
    assertTrue(res.get("timedOut").asBoolean());
    assertFalse(res.get("results").get(0).get("start").asBoolean());
    assertTrue(res.get("results").get(1).get("start").asBoolean());
  }

  @Test
  void 형식_앞뒤_공백은_빼고_검사한다() {
    final JsonNode res = test("  {level} {message}\t", "UTC", "ERROR x");
    assertTrue(res.get("valid").asBoolean());
    assertEquals("x", res.get("results").get(0).get("message").asString());
  }

  @Test
  void 시간_제한을_넘은_줄은_시작_줄이_아니고_timedOut이다() {
    final JsonNode res =
        test("regex:^(?<message>(.*a){25})$", "UTC", "a".repeat(40) + "!", "aaa");
    assertTrue(res.get("timedOut").asBoolean());
    assertFalse(res.get("results").get(0).get("start").asBoolean());
    assertEquals(2, res.get("results").size());
  }
}
