package io.monitor.collector;

import java.util.Locale;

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

  private LogLevels() {}

  static String fromName(final String name) {
    return switch (name.strip().toUpperCase(Locale.ROOT)) {
      case TRACE, "VERBOSE" -> TRACE;
      case DEBUG -> DEBUG;
      case WARN, "WARNING" -> WARN;
      case ERROR, "ERR", "CRITICAL", "CRIT", "FATAL", "PANIC", "DPANIC", "EMERG", "ALERT" -> ERROR;
      default -> INFO;
    };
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

  static String defaultLevel() {
    return INFO;
  }
}
