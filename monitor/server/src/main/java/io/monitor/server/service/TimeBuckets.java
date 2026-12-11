package io.monitor.server.service;

import java.time.Duration;
import java.time.Instant;

public final class TimeBuckets {

  private TimeBuckets() {}

  public static Instant floor(final Instant time, final Duration size) {
    final long seconds = size.toSeconds();
    return Instant.ofEpochSecond(Math.floorDiv(time.getEpochSecond(), seconds) * seconds);
  }
}
