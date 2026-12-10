package io.monitor.server.logformat;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class LogFormatTimes {

  private static final Duration MAX_CLOCK_AHEAD = Duration.ofHours(1);
  private static final String UTC_DESIGNATOR = "Z";
  private static final int OFFSET_HOURS_LENGTH = 3;
  private static final int EPOCH_MILLIS_DIGITS = 13;

  private static final String FRACTION = "(?:[.,]\\d{1,9})?";
  private static final String ISO =
      "(?<date>\\d{4}-\\d{2}-\\d{2})[T ](?<clock>\\d{2}:\\d{2}:\\d{2}" + FRACTION + ")"
          + "(?<zone>Z|[+-]\\d{2}:?\\d{2})?";
  private static final String SLASHED = "\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}" + FRACTION;
  private static final String ACCESS_LOG =
      "\\d{2}/[A-Z][a-z]{2}/\\d{4}:\\d{2}:\\d{2}:\\d{2} [+-]\\d{4}";
  private static final String PHP = "\\d{2}-[A-Z][a-z]{2}-\\d{4} \\d{2}:\\d{2}:\\d{2}";
  private static final String SYSLOG = "[A-Z][a-z]{2} {1,2}\\d{1,2} \\d{2}:\\d{2}:\\d{2}";
  private static final String TIME_ONLY = "\\d{2}:\\d{2}:\\d{2}" + FRACTION;
  private static final String EPOCH = "\\d{13}|\\d{10}";

  private static final DateTimeFormatter ACCESS_LOG_FORMAT =
      DateTimeFormatter.ofPattern("dd/MMM/yyyy:HH:mm:ss Z", Locale.ROOT);
  private static final DateTimeFormatter PHP_FORMAT =
      DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss", Locale.ROOT);
  private static final DateTimeFormatter SYSLOG_FORMAT =
      DateTimeFormatter.ofPattern("yyyy MMM d HH:mm:ss", Locale.ROOT);
  private static final Pattern SPACES = Pattern.compile(" +");

  private static final List<AutoForm> AUTO_FORMS =
      List.of(
          new AutoForm(ISO, LogFormatTimes::parseIso),
          new AutoForm(SLASHED, LogFormatTimes::parseSlashed),
          new AutoForm(ACCESS_LOG, LogFormatTimes::parseAccessLog),
          new AutoForm(PHP, LogFormatTimes::parsePhp),
          new AutoForm(SYSLOG, LogFormatTimes::parseSyslog),
          new AutoForm(TIME_ONLY, LogFormatTimes::parseTimeOnly),
          new AutoForm(EPOCH, LogFormatTimes::parseEpoch));

  static final String AUTO_REGEX = autoRegex();

  private LogFormatTimes() {}

  static Optional<Instant> parseAuto(final String text, final Clock clock) {
    final String value = text.strip();
    for (final AutoForm form : AUTO_FORMS) {
      final Matcher matcher = form.pattern().matcher(value);
      if (matcher.matches()) {
        return parseSafely(() -> form.parser().apply(matcher, clock));
      }
    }
    return Optional.empty();
  }

  static Optional<Instant> parsePattern(
      final DateTimeFormatter formatter, final String text, final Clock clock) {
    return parseSafely(
        () ->
            toInstant(
                formatter.parseBest(
                    text,
                    ZonedDateTime::from,
                    OffsetDateTime::from,
                    LocalDateTime::from,
                    LocalTime::from,
                    LocalDate::from),
                clock));
  }

  private static Instant toInstant(final TemporalAccessor parsed, final Clock clock) {
    return switch (parsed) {
      case ZonedDateTime zoned -> zoned.toInstant();
      case OffsetDateTime offset -> offset.toInstant();
      case LocalDateTime local -> atZone(local, clock);
      case LocalTime time -> todayAt(time, clock);
      case LocalDate date -> atZone(date.atStartOfDay(), clock);
      default -> throw new DateTimeException("unsupported time");
    };
  }

  private static String autoRegex() {
    final StringBuilder regex = new StringBuilder("(?:");
    for (int i = 0; i < AUTO_FORMS.size(); i++) {
      if (i > 0) {
        regex.append('|');
      }
      regex.append("(?:").append(withoutGroupNames(AUTO_FORMS.get(i).regex())).append(')');
    }
    return regex.append(")(?!\\d)").toString();
  }

  private static String withoutGroupNames(final String regex) {
    return regex.replaceAll("\\(\\?<[a-z]+>", "(?:");
  }

  private static Optional<Instant> parseSafely(final TimeSupplier supplier) {
    try {
      return Optional.of(supplier.get());
    } catch (final DateTimeException | ArithmeticException e) {
      return Optional.empty();
    }
  }

  private static Instant parseIso(final Matcher matcher, final Clock clock) {
    final LocalDateTime local =
        LocalDateTime.parse(
            matcher.group("date") + "T" + matcher.group("clock").replace(',', '.'));
    final String zone = matcher.group("zone");
    if (zone == null) {
      return atZone(local, clock);
    }
    return local.toInstant(toOffset(zone));
  }

  private static ZoneOffset toOffset(final String zone) {
    if (UTC_DESIGNATOR.equals(zone)) {
      return ZoneOffset.UTC;
    }
    if (zone.indexOf(':') < 0) {
      return ZoneOffset.of(
          zone.substring(0, OFFSET_HOURS_LENGTH) + ":" + zone.substring(OFFSET_HOURS_LENGTH));
    }
    return ZoneOffset.of(zone);
  }

  private static Instant parseSlashed(final Matcher matcher, final Clock clock) {
    final String text = matcher.group().replace('/', '-').replace(' ', 'T').replace(',', '.');
    return atZone(LocalDateTime.parse(text), clock);
  }

  private static Instant parseAccessLog(final Matcher matcher, final Clock clock) {
    return OffsetDateTime.parse(matcher.group(), ACCESS_LOG_FORMAT).toInstant();
  }

  private static Instant parsePhp(final Matcher matcher, final Clock clock) {
    return atZone(LocalDateTime.parse(matcher.group(), PHP_FORMAT), clock);
  }

  private static Instant parseSyslog(final Matcher matcher, final Clock clock) {
    final String text = SPACES.matcher(matcher.group()).replaceAll(" ");
    final int year = LocalDate.now(clock).getYear();
    final Instant thisYear = atZone(LocalDateTime.parse(year + " " + text, SYSLOG_FORMAT), clock);
    if (thisYear.isAfter(clock.instant().plus(MAX_CLOCK_AHEAD))) {
      return atZone(LocalDateTime.parse((year - 1) + " " + text, SYSLOG_FORMAT), clock);
    }
    return thisYear;
  }

  private static Instant parseTimeOnly(final Matcher matcher, final Clock clock) {
    return todayAt(LocalTime.parse(matcher.group().replace(',', '.')), clock);
  }

  private static Instant parseEpoch(final Matcher matcher, final Clock clock) {
    final long value = Long.parseLong(matcher.group());
    if (matcher.group().length() == EPOCH_MILLIS_DIGITS) {
      return Instant.ofEpochMilli(value);
    }
    return Instant.ofEpochSecond(value);
  }

  private static Instant atZone(final LocalDateTime dateTime, final Clock clock) {
    return dateTime.atZone(clock.getZone()).toInstant();
  }

  private static Instant todayAt(final LocalTime time, final Clock clock) {
    final LocalDate today = LocalDate.now(clock);
    final Instant todayInstant = atZone(today.atTime(time), clock);
    if (todayInstant.isAfter(clock.instant().plus(MAX_CLOCK_AHEAD))) {
      return atZone(today.minusDays(1).atTime(time), clock);
    }
    return todayInstant;
  }

  private record AutoForm(
      String regex, Pattern pattern, BiFunction<Matcher, Clock, Instant> parser) {

    private AutoForm(final String regex, final BiFunction<Matcher, Clock, Instant> parser) {
      this(regex, Pattern.compile(regex), parser);
    }
  }

  @FunctionalInterface
  private interface TimeSupplier {
    Instant get();
  }
}
