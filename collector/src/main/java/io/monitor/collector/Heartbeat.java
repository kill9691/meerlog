package io.monitor.collector;

import java.time.Instant;
import java.util.List;

record Heartbeat(String host, List<App> apps) {

  enum LogStatus {
    OK,
    NO_DIR,
    NO_FILE,
    READ_ERROR
  }

  enum Health {
    UP,
    DOWN
  }

  record App(String name, LogStatus logStatus, Instant lastLogAt, Health health) {}
}
