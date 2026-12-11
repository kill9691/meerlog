package io.monitor.server.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.service.LogCountService;
import io.monitor.server.service.TimeBuckets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogsDtoTest {

  @Test
  void 저장할_로그_시각은_DB_정밀도인_마이크로초로_버려_집계_칸과_어긋나지_않는다() {
    final LogsDto.Post.Log log =
        new LogsDto.Post.Log(Instant.parse("2026-12-10T05:21:59.9999995Z"), "INFO", "l", "m");
    final LogsDto.Post.Log stored =
        new LogsDto.Post.Req("PC1", "order", List.of(log)).toStorable().logs().getFirst();
    assertEquals(Instant.parse("2026-12-10T05:21:59.999999Z"), stored.time());
    assertEquals(
        Instant.parse("2026-12-10T05:21:00Z"),
        TimeBuckets.floor(stored.time(), LogCountService.MINUTE));
  }

  @Test
  void 저장할_로그는_NUL_문자를_지운다() {
    final LogsDto.Post.Log log =
        new LogsDto.Post.Log(Instant.parse("2026-12-10T05:21:00Z"), "IN\0FO", "l\0", "m\0");
    final LogsDto.Post.Req stored =
        new LogsDto.Post.Req("PC\0" + "1", "or\0der", List.of(log)).toStorable();
    assertEquals("PC1", stored.host());
    assertEquals("order", stored.app());
    assertEquals(new LogsDto.Post.Log(log.time(), "INFO", "l", "m"), stored.logs().getFirst());
  }
}
