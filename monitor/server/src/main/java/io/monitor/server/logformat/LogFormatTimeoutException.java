package io.monitor.server.logformat;

public class LogFormatTimeoutException extends RuntimeException {

  LogFormatTimeoutException() {
    super("log format match timed out", null, false, false);
  }
}
