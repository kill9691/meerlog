package io.monitor.collector;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

final class AutoLogTime {

  private static final String ISO =
      "\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,9})?(?:Z|[+-]\\d{2}:?\\d{2})?";
  private static final String SLASHED =
      "\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,9})?";
  private static final String ACCESS_LOG =
      "\\d{2}/[A-Z][a-z]{2}/\\d{4}:\\d{2}:\\d{2}:\\d{2} [+-]\\d{4}";
  private static final String PHP = "\\d{2}-[A-Z][a-z]{2}-\\d{4} \\d{2}:\\d{2}:\\d{2}";
  private static final String SYSLOG = "[A-Z][a-z]{2} {1,2}\\d{1,2} \\d{2}:\\d{2}:\\d{2}";
  private static final String EPOCH_MILLIS = "\\d{13}(?!\\d)";
  private static final String EPOCH_SECONDS = "\\d{10}(?!\\d)";
  private static final String TIME_OF_DAY = "\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,9})?";

  static final String REGEX =
      String.join(
          "|", ISO, SLASHED, ACCESS_LOG, PHP, SYSLOG, EPOCH_MILLIS, EPOCH_SECONDS, TIME_OF_DAY);

  private static final int MAX_FRACTION_DIGITS = 9;
  private static final char TIME_SEPARATOR = 'T';
  private static final Pattern NUMERIC_OFFSET = Pattern.compile("([+-]\\d{2})(\\d{2})$");
  private static final Pattern DATE_TIME_SPACE = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}) ");
  private static final Pattern SPACES = Pattern.compile(" +");
  private static final DateTimeFormatter SLASHED_TIME =
      new DateTimeFormatterBuilder()
          .appendPattern("uuuu/MM/dd HH:mm:ss")
          .optionalStart()
          .appendFraction(ChronoField.NANO_OF_SECOND, 1, MAX_FRACTION_DIGITS, true)
          .optionalEnd()
          .toFormatter(Locale.ROOT);
  private static final DateTimeFormatter ACCESS_LOG_TIME =
      DateTimeFormatter.ofPattern("dd/MMM/uuuu:HH:mm:ss Z", Locale.ROOT);
  private static final DateTimeFormatter PHP_TIME =
      DateTimeFormatter.ofPattern("dd-MMM-uuuu HH:mm:ss", Locale.ROOT);
  private static final DateTimeFormatter SYSLOG_TIME =
      DateTimeFormatter.ofPattern("MMM d HH:mm:ss", Locale.ROOT);

  private record Kind(Pattern pattern, BiFunction<String, Clock, Instant> parser) {}

  private static final List<Kind> KINDS =
      List.of(
          new Kind(Pattern.compile(ISO), AutoLogTime::iso),
          new Kind(Pattern.compile(SLASHED), AutoLogTime::slashed),
          new Kind(Pattern.compile(ACCESS_LOG), AutoLogTime::accessLog),
          new Kind(Pattern.compile(PHP), AutoLogTime::php),
          new Kind(Pattern.compile(SYSLOG), AutoLogTime::syslog),
          new Kind(Pattern.compile(EPOCH_MILLIS), AutoLogTime::epochMillis),
          new Kind(Pattern.compile(EPOCH_SECONDS), AutoLogTime::epochSeconds),
          new Kind(Pattern.compile(TIME_OF_DAY), LogTimes::todayAt));

  private AutoLogTime() {}

  static Optional<Instant> parse(final String text, final Clock clock) {
    for (final Kind kind : KINDS) {
      if (kind.pattern().matcher(text).matches()) {
        return tryParse(kind, text, clock);
      }
    }
    return Optional.empty();
  }

  private static Optional<Instant> tryParse(final Kind kind, final String text, final Clock clock) {
    try {
      return Optional.of(kind.parser().apply(text, clock));
    } catch (final DateTimeException | ArithmeticException invalid) {
      return Optional.empty();
    }
  }

  private static Instant iso(final String text, final Clock clock) {
    final String iso =
        NUMERIC_OFFSET
            .matcher(DATE_TIME_SPACE.matcher(text).replaceFirst("$1T").replace(',', '.'))
            .replaceFirst("$1:$2");
    if (hasOffset(iso)) {
      return OffsetDateTime.parse(iso).toInstant();
    }
    return LogTimes.atCollectorZone(LocalDateTime.parse(iso), clock);
  }

  private static boolean hasOffset(final String iso) {
    final String time = iso.substring(iso.indexOf(TIME_SEPARATOR));
    return time.endsWith("Z") || time.indexOf('+') >= 0 || time.indexOf('-') >= 0;
  }

  private static Instant slashed(final String text, final Clock clock) {
    return LogTimes.resolve(SLASHED_TIME.parse(text.replace(',', '.')), clock);
  }

  private static Instant accessLog(final String text, final Clock clock) {
    return LogTimes.resolve(ACCESS_LOG_TIME.parse(text), clock);
  }

  private static Instant php(final String text, final Clock clock) {
    return LogTimes.resolve(PHP_TIME.parse(text), clock);
  }

  private static Instant syslog(final String text, final Clock clock) {
    return LogTimes.resolve(SYSLOG_TIME.parse(SPACES.matcher(text).replaceAll(" ")), clock);
  }

  private static Instant epochMillis(final String text, final Clock clock) {
    return Instant.ofEpochMilli(Long.parseLong(text));
  }

  private static Instant epochSeconds(final String text, final Clock clock) {
    return Instant.ofEpochSecond(Long.parseLong(text));
  }
}
