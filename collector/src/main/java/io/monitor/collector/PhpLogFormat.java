package io.monitor.collector;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PhpLogFormat implements LogFormat {

  private static final String NAME = "PHP";
  private static final String ERROR_LOG_LOGGER = "php";
  private static final char LINE_START = '[';
  private static final int MIN_START_LENGTH = 2;

  private static final Pattern MONOLOG =
      Pattern.compile(
          "^\\[(?<time>[^\\]]+)\\] (?<channel>[\\w.-]+)\\."
              + "(?<level>DEBUG|INFO|NOTICE|WARNING|ERROR|CRITICAL|ALERT|EMERGENCY): "
              + "(?<message>.*)$");
  private static final Pattern ERROR_LOG =
      Pattern.compile(
          "^\\[(?<date>\\d{2}-[A-Z][a-z]{2}-\\d{4}) (?<time>\\d{2}:\\d{2}:\\d{2})"
              + " (?<zone>[^\\]]+)\\] (?:PHP (?<type>[A-Za-z ]+?):\\s+)?(?<message>.*)$");
  private static final Pattern DATE_TIME_SPACE = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}) ");
  private static final DateTimeFormatter ERROR_LOG_TIME =
      DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss", Locale.ROOT);

  private final Clock clock;

  PhpLogFormat(final Clock clock) {
    this.clock = clock;
  }

  @Override
  public String name() {
    return NAME;
  }

  @Override
  public LogLine read(final String line) {
    if (!mayStart(line)) {
      return LogLine.CONTINUATION;
    }
    return monolog(line).or(() -> errorLog(line)).orElse(LogLine.CONTINUATION);
  }

  private Optional<LogLine> monolog(final String line) {
    final Matcher matcher = MONOLOG.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(
        new LogLine.Start(
            monologTime(matcher.group("time")),
            LogLevels.fromName(matcher.group("level")),
            matcher.group("channel"),
            matcher.group("message")));
  }

  private Optional<LogLine> errorLog(final String line) {
    final Matcher matcher = ERROR_LOG.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(
        new LogLine.Start(
            errorLogTime(matcher),
            LogLevels.fromPhpErrorType(matcher.group("type")),
            ERROR_LOG_LOGGER,
            matcher.group("message")));
  }

  private Instant monologTime(final String text) {
    final String iso = DATE_TIME_SPACE.matcher(text.strip()).replaceFirst("$1T");
    try {
      return OffsetDateTime.parse(iso).toInstant();
    } catch (final DateTimeException withoutOffset) {
      return localTime(iso);
    }
  }

  private Instant localTime(final String iso) {
    try {
      return LogTimes.atCollectorZone(LocalDateTime.parse(iso), clock);
    } catch (final DateTimeException notIso) {
      return clock.instant();
    }
  }

  private Instant errorLogTime(final Matcher matcher) {
    final LocalDateTime dateTime =
        LocalDateTime.parse(matcher.group("date") + " " + matcher.group("time"), ERROR_LOG_TIME);
    return zone(matcher.group("zone"))
        .map(zone -> dateTime.atZone(zone).toInstant())
        .orElseGet(() -> LogTimes.atCollectorZone(dateTime, clock));
  }

  private static Optional<ZoneId> zone(final String id) {
    try {
      return Optional.of(ZoneId.of(id));
    } catch (final DateTimeException unknownZone) {
      return Optional.empty();
    }
  }

  private static boolean mayStart(final String line) {
    return line.length() >= MIN_START_LENGTH
        && line.charAt(0) == LINE_START
        && Character.isDigit(line.charAt(1));
  }
}
