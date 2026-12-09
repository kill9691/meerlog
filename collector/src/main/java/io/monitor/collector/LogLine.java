package io.monitor.collector;

import java.time.Instant;

sealed interface LogLine {

  LogLine CONTINUATION = new Continuation();
  LogLine IGNORED = new Ignored();

  record Start(Instant time, String level, String logger, String message) implements LogLine {}

  record Ignored() implements LogLine {}

  record Continuation() implements LogLine {}
}
