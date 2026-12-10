package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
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

  @ParameterizedTest
  @CsvSource({
    "10, TRACE", "50, ERROR", "100, DEBUG", "200, INFO", "250, INFO", "300, WARN", "400, ERROR",
    "500, ERROR", "550, ERROR", "600, ERROR", "350, INFO", "700, INFO"
  })
  void 숫자_등급은_범위로_pino와_Monolog를_구분한다(final long number, final String expected) {
    assertEquals(expected, LogLevels.fromNumber(number));
  }

  @ParameterizedTest
  @CsvSource({
    "EMERGENCY, ERROR", "emergency, ERROR", "NOTICE, INFO",
  })
  void 등급_이름_보완(final String name, final String expected) {
    assertEquals(expected, LogLevels.fromName(name));
  }

  @ParameterizedTest
  @CsvSource({
    "Fatal error, ERROR",
    "Parse error, ERROR",
    "Recoverable fatal error, ERROR",
    "Catchable fatal error, ERROR",
    "Warning, WARN",
    "Notice, INFO",
    "Deprecated, WARN",
    "Strict Standards, WARN",
  })
  void PHP_오류_종류(final String type, final String expected) {
    assertEquals(expected, LogLevels.fromPhpErrorType(type));
  }

  @ParameterizedTest
  @CsvSource({
    "E, ERROR", "f, ERROR", "C, ERROR", "A, ERROR", "W, WARN", "I, INFO", "D, DEBUG", "T, TRACE",
    "V, TRACE", "information, INFO", "notice, INFO"
  })
  void 자리표시자_등급은_아는_이름과_한_글자만(final String name, final String expected) {
    assertEquals(expected, LogLevels.fromKnownNameOrInitial(name).orElseThrow());
  }

  @ParameterizedTest
  @CsvSource({"X", "at", "more", "NOTSET", "B"})
  void 모르는_등급_단어는_자리표시자에서_거절한다(final String name) {
    assertTrue(LogLevels.fromKnownNameOrInitial(name).isEmpty());
  }

  @Test
  void 단일_글자는_기존_이름_변환에_영향이_없다() {
    assertEquals("INFO", LogLevels.fromName("E"));
    assertEquals("INFO", LogLevels.fromPhpErrorType(null));
  }
}
