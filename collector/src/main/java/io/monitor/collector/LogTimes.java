package io.monitor.collector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalQueries;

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
    return todayAt(LocalTime.parse(time.replace(',', '.')), clock.getZone(), clock);
  }

  static Instant resolve(final TemporalAccessor parsed, final Clock clock) {
    if (parsed.isSupported(ChronoField.INSTANT_SECONDS)) {
      return Instant.from(parsed);
    }
    ZoneId zone = parsed.query(TemporalQueries.zone());
    if (zone == null) {
      zone = clock.getZone();
    }
    LocalTime timeOfDay = parsed.query(TemporalQueries.localTime());
    if (timeOfDay == null) {
      timeOfDay = LocalTime.MIDNIGHT;
    }
    final LocalDate date = parsed.query(TemporalQueries.localDate());
    if (date != null) {
      return date.atTime(timeOfDay).atZone(zone).toInstant();
    }
    if (parsed.isSupported(ChronoField.MONTH_OF_YEAR)
        && parsed.isSupported(ChronoField.DAY_OF_MONTH)) {
      return thisOrLastYear(MonthDay.from(parsed), timeOfDay, zone, clock);
    }
    return todayAt(timeOfDay, zone, clock);
  }

  private static Instant todayAt(final LocalTime timeOfDay, final ZoneId zone, final Clock clock) {
    final LocalDate today = LocalDate.now(clock.withZone(zone));
    final Instant todayInstant = today.atTime(timeOfDay).atZone(zone).toInstant();
    if (isAhead(todayInstant, clock)) {
      return today.minusDays(1).atTime(timeOfDay).atZone(zone).toInstant();
    }
    return todayInstant;
  }

  private static Instant thisOrLastYear(
      final MonthDay monthDay, final LocalTime timeOfDay, final ZoneId zone, final Clock clock) {
    final int year = LocalDate.now(clock.withZone(zone)).getYear();
    final Instant thisYear = monthDay.atYear(year).atTime(timeOfDay).atZone(zone).toInstant();
    if (isAhead(thisYear, clock)) {
      return monthDay.atYear(year - 1).atTime(timeOfDay).atZone(zone).toInstant();
    }
    return thisYear;
  }

  private static boolean isAhead(final Instant time, final Clock clock) {
    return time.isAfter(clock.instant().plus(MAX_CLOCK_AHEAD));
  }
}
