package io.monitor.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.dto.LogsDto;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LogCountServiceTest {

  private static LogsDto.Post.Log log(final String time, final String level) {
    return new LogsDto.Post.Log(Instant.parse(time), level, "x", "m");
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-10T05:21:59.999Z,PT1M,2026-12-10T05:21:00Z",
    "2026-12-10T05:21:00Z,PT1M,2026-12-10T05:21:00Z",
    "2026-12-10T05:59:59Z,PT1H,2026-12-10T05:00:00Z",
    "2026-12-10T05:29:59Z,PT10M,2026-12-10T05:20:00Z",
    "1969-12-31T23:59:30Z,PT1M,1969-12-31T23:59:00Z"
  })
  void 칸_시작은_UTC_epoch_기준으로_내린다(
      final String time, final Duration size, final String bucketAt) {
    assertEquals(Instant.parse(bucketAt), TimeBuckets.floor(Instant.parse(time), size));
  }

  @Test
  void 칸과_등급별로_묶고_칸_등급_순서로_정렬한다() {
    final List<LogsDto.Post.Log> logs =
        List.of(
            log("2026-12-10T05:22:10Z", "INFO"),
            log("2026-12-10T05:21:59Z", "INFO"),
            log("2026-12-10T05:21:00Z", "ERROR"),
            log("2026-12-10T05:21:30Z", "INFO"),
            log("2026-12-10T06:00:00Z", "ERROR"));
    final Map<LogCountService.Key, Long> minutes =
        LogCountService.countByBucket(logs, LogCountService.MINUTE);
    assertEquals(
        List.of(
            new LogCountService.Key(Instant.parse("2026-12-10T05:21:00Z"), "ERROR"),
            new LogCountService.Key(Instant.parse("2026-12-10T05:21:00Z"), "INFO"),
            new LogCountService.Key(Instant.parse("2026-12-10T05:22:00Z"), "INFO"),
            new LogCountService.Key(Instant.parse("2026-12-10T06:00:00Z"), "ERROR")),
        new ArrayList<>(minutes.keySet()));
    assertEquals(List.of(1L, 2L, 1L, 1L), new ArrayList<>(minutes.values()));
    final Map<LogCountService.Key, Long> hours =
        LogCountService.countByBucket(logs, LogCountService.HOUR);
    assertEquals(
        List.of(
            new LogCountService.Key(Instant.parse("2026-12-10T05:00:00Z"), "ERROR"),
            new LogCountService.Key(Instant.parse("2026-12-10T05:00:00Z"), "INFO"),
            new LogCountService.Key(Instant.parse("2026-12-10T06:00:00Z"), "ERROR")),
        new ArrayList<>(hours.keySet()));
    assertEquals(List.of(1L, 3L, 1L), new ArrayList<>(hours.values()));
  }
}
