package io.monitor.collector;

import java.util.Locale;
import java.util.Optional;

final class LogLevels {

  private static final String TRACE = "TRACE";
  private static final String DEBUG = "DEBUG";
  private static final String INFO = "INFO";
  private static final String WARN = "WARN";
  private static final String ERROR = "ERROR";

  private static final long PINO_TRACE = 10;
  private static final long PINO_DEBUG = 20;
  private static final long PINO_INFO = 30;
  private static final long PINO_WARN = 40;
  private static final long PINO_ERROR = 50;
  private static final long PINO_FATAL = 60;

  private static final long MONOLOG_LOWEST = 100;
  private static final long MONOLOG_HIGHEST = 600;
  private static final long MONOLOG_DEBUG = 100;
  private static final long MONOLOG_WARNING = 300;
  private static final long MONOLOG_ERROR = 400;
  private static final long MONOLOG_CRITICAL = 500;
  private static final long MONOLOG_ALERT = 550;
  private static final long MONOLOG_EMERGENCY = 600;

  private LogLevels() {}

  static String fromName(final String name) {
    return fromKnownName(name).orElse(INFO);
  }

  static Optional<String> fromKnownName(final String name) {
    return Optional.ofNullable(
        switch (name.strip().toUpperCase(Locale.ROOT)) {
          case TRACE, "VERBOSE" -> TRACE;
          case DEBUG -> DEBUG;
          case INFO, "INFORMATION", "NOTICE" -> INFO;
          case WARN, "WARNING" -> WARN;
          case ERROR,
              "ERR",
              "CRITICAL",
              "CRIT",
              "FATAL",
              "PANIC",
              "DPANIC",
              "EMERG",
              "EMERGENCY",
              "ALERT" ->
              ERROR;
          default -> null;
        });
  }

  static Optional<String> fromKnownNameOrInitial(final String name) {
    return fromKnownName(name).or(() -> fromInitial(name));
  }

  private static Optional<String> fromInitial(final String name) {
    return Optional.ofNullable(
        switch (name.strip().toUpperCase(Locale.ROOT)) {
          case "T", "V" -> TRACE;
          case "D" -> DEBUG;
          case "I" -> INFO;
          case "W" -> WARN;
          case "E", "F", "C", "A" -> ERROR;
          default -> null;
        });
  }

  static String fromNumber(final long number) {
    if (number >= MONOLOG_LOWEST && number <= MONOLOG_HIGHEST) {
      return fromMonologNumber(number);
    }
    return fromPinoNumber(number);
  }

  static String fromPinoNumber(final long number) {
    if (number == PINO_TRACE) {
      return TRACE;
    }
    if (number == PINO_DEBUG) {
      return DEBUG;
    }
    if (number == PINO_WARN) {
      return WARN;
    }
    if (number == PINO_ERROR || number == PINO_FATAL) {
      return ERROR;
    }
    return INFO;
  }

  private static String fromMonologNumber(final long number) {
    if (number == MONOLOG_DEBUG) {
      return DEBUG;
    }
    if (number == MONOLOG_WARNING) {
      return WARN;
    }
    if (number == MONOLOG_ERROR
        || number == MONOLOG_CRITICAL
        || number == MONOLOG_ALERT
        || number == MONOLOG_EMERGENCY) {
      return ERROR;
    }
    return INFO;
  }

  static String fromPhpErrorType(final String type) {
    if (type == null) {
      return INFO;
    }
    final String upper = type.strip().toUpperCase(Locale.ROOT);
    if (upper.contains("DEPRECATED") || upper.contains("STRICT") || upper.contains("WARNING")) {
      return WARN;
    }
    if (upper.contains("NOTICE")) {
      return INFO;
    }
    if (upper.contains("ERROR")) {
      return ERROR;
    }
    return INFO;
  }

  static String defaultLevel() {
    return INFO;
  }
}
