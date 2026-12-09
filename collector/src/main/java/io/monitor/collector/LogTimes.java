package io.monitor.collector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

final class LogTimes {

  private static final Duration MAX_CLOCK_AHEAD = Duration.ofHours(1);

  private LogTimes() {}

  static LocalDateTime parseLocal(final String date, final String time) {
    return LocalDateTime.parse(date + "T" + time.replace(',', '.'));
  }

  static Instant atCollectorZone(final LocalDateTime dateTime, final Clock clock) {
    return dateTime.atZone(clock.getZone()).toInstant();
  }

  static Instant todayAt(final String time, final Clock clock) {
    final LocalTime timeOfDay = LocalTime.parse(time.replace(',', '.'));
    final LocalDate today = LocalDate.now(clock);
    final Instant todayInstant = atCollectorZone(today.atTime(timeOfDay), clock);
    if (todayInstant.isAfter(clock.instant().plus(MAX_CLOCK_AHEAD))) {
      return atCollectorZone(today.minusDays(1).atTime(timeOfDay), clock);
    }
    return todayInstant;
  }
}
