package io.monitor.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LogsServiceTest {

  @ParameterizedTest
  @CsvSource({
    "60,1",
    "360,1",
    "361,5",
    "3600,10",
    "3660,60",
    "7200,60",
    "21600,60",
    "21660,300",
    "86400,300",
    "259200,900",
    "604800,3600"
  })
  void 칸_수가_360_이하인_가장_작은_칸을_고른다(final int seconds, final int slotSeconds) {
    assertEquals(slotSeconds, LogsService.slotSecondsFor(seconds));
  }

  @ParameterizedTest
  @CsvSource({
    "1,LOG",
    "5,LOG",
    "10,LOG",
    "60,MINUTE",
    "300,MINUTE",
    "900,MINUTE",
    "3600,HOUR"
  })
  void 칸_크기로_건수_출처를_고른다(final int slotSeconds, final LogsService.CountSource source) {
    assertEquals(source, LogsService.sourceFor(slotSeconds));
  }
}
