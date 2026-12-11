package io.monitor.server.service.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DashboardSummaryServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-10T06:20:11Z");

  @Test
  void 에러_집계는_진행_중_분을_포함한_60분이다() {
    assertEquals(
        Instant.parse("2026-12-10T05:21:00Z"), DashboardSummaryService.errorFrom(NOW));
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-08T06:20:11Z,true",
    "2026-12-08T06:20:10Z,false",
    "2026-12-10T06:20:11Z,true",
    "2026-12-10T06:20:12Z,false",
    "2026-12-09T15:00:00Z,true"
  })
  void 기준_시각은_지금부터_48시간_전까지만_받는다(final String since, final boolean allowed) {
    assertEquals(allowed, DashboardSummaryService.isAllowedSince(Instant.parse(since), NOW));
  }
}
