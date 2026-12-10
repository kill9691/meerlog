package io.monitor.server.logformat;

import java.util.Locale;
import java.util.Optional;

final class LogFormatLevels {

  static final String TRACE = "TRACE";
  static final String DEBUG = "DEBUG";
  static final String INFO = "INFO";
  static final String WARN = "WARN";
  static final String ERROR = "ERROR";

  private LogFormatLevels() {}

  static Optional<String> fromKnown(final String word) {
    return switch (word.strip().toUpperCase(Locale.ROOT)) {
      case TRACE, "VERBOSE", "T", "V" -> Optional.of(TRACE);
      case DEBUG, "D" -> Optional.of(DEBUG);
      case INFO, "INFORMATION", "NOTICE", "I" -> Optional.of(INFO);
      case WARN, "WARNING", "W" -> Optional.of(WARN);
      case ERROR,
          "ERR",
          "CRITICAL",
          "CRIT",
          "FATAL",
          "PANIC",
          "DPANIC",
          "EMERG",
          "EMERGENCY",
          "ALERT",
          "E",
          "F",
          "C",
          "A" ->
          Optional.of(ERROR);
      default -> Optional.empty();
    };
  }
}
