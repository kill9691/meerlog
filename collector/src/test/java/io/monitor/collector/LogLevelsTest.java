package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LogLevelsTest {

  @ParameterizedTest
  @CsvSource({
    "TRACE, TRACE",
    "verbose, TRACE",
    "Verbose, TRACE",
    "debug, DEBUG",
    "INFO, INFO",
    "information, INFO",
    "Information, INFO",
    "WARNING, WARN",
    "warn, WARN",
    "error, ERROR",
    "err, ERROR",
    "CRITICAL, ERROR",
    "crit, ERROR",
    "FATAL, ERROR",
    "fatal, ERROR",
    "panic, ERROR",
    "dpanic, ERROR",
    "emerg, ERROR",
    "alert, ERROR",
    "notice, INFO",
    "NOTSET, INFO",
  })
  void 등급_이름을_다섯_가지로_바꾼다(final String name, final String expected) {
    assertEquals(expected, LogLevels.fromName(name));
  }

  @ParameterizedTest
  @CsvSource({
    "10, TRACE", "20, DEBUG", "30, INFO", "40, WARN", "50, ERROR", "60, ERROR", "35, INFO"
  })
  void pino_숫자_등급을_바꾼다(final long number, final String expected) {
    assertEquals(expected, LogLevels.fromPinoNumber(number));
  }
}
