package io.monitor.collector;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PythonLogFormat implements LogFormat {

  private static final String NAME = "PYTHON";
  private static final String ROOT_LOGGER = "root";
  private static final String GUNICORN_LOGGER = "gunicorn";
  private static final String UVICORN_LOGGER = "uvicorn";
  private static final int UVICORN_LEVEL_WIDTH = 9;
  private static final char GUNICORN_START = '[';
  private static final String LEVEL_INITIALS = "DIWECF";

  private static final String LEVEL = "(?<level>DEBUG|INFO|WARNING|WARN|ERROR|CRITICAL|FATAL)";
  private static final String TIMESTAMP =
      "(?<date>\\d{4}-\\d{2}-\\d{2})[T ](?<time>\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,6})?)";

  private static final Pattern DEFAULT_FORMAT =
      Pattern.compile("^" + TIMESTAMP + " - (?<logger>\\S+) - " + LEVEL + " - (?<message>.*)$");
  private static final Pattern LEVEL_AFTER_TIME =
      Pattern.compile(
          "^" + TIMESTAMP + "\\s*(?:[-|:]\\s*)?\\[?" + LEVEL + "\\]?(?=[\\s:|]|$)"
              + "\\s*(?:[-|:]\\s*)?(?<rest>.*)$");
  private static final Pattern BRACKETED_LOGGER =
      Pattern.compile("^\\[(?<logger>[^\\]]+)\\]\\s*(?:[-:]\\s*)?(?<message>.*)$");
  private static final Pattern NAMED_LOGGER =
      Pattern.compile(
          "^(?<logger>[\\w\\-]+(?:\\.[\\w\\-]+)+)(?::|\\s+-)\\s+(?<message>.*)$");
  private static final Pattern BASIC_CONFIG =
      Pattern.compile("^" + LEVEL + ":(?<logger>[^\\s:]+):(?<message>.*)$");
  private static final Pattern UVICORN =
      Pattern.compile("^" + LEVEL + ":(?<padding> +)(?<message>\\S.*)$");
  private static final Pattern GUNICORN =
      Pattern.compile(
          "^\\[(?<date>\\d{4}-\\d{2}-\\d{2}) (?<time>\\d{2}:\\d{2}:\\d{2}) (?<offset>[+-]\\d{4})\\]"
              + " \\[\\d+\\] \\[" + LEVEL + "\\] (?<message>.*)$");

  private final Clock clock;

  PythonLogFormat(final Clock clock) {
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
    return defaultFormat(line)
        .or(() -> levelAfterTime(line))
        .or(() -> basicConfig(line))
        .or(() -> uvicorn(line))
        .or(() -> gunicorn(line))
        .orElse(LogLine.CONTINUATION);
  }

  private Optional<LogLine> defaultFormat(final String line) {
    final Matcher matcher = DEFAULT_FORMAT.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(
        start(localTime(matcher), matcher, matcher.group("logger"), matcher.group("message")));
  }

  private Optional<LogLine> levelAfterTime(final String line) {
    final Matcher matcher = LEVEL_AFTER_TIME.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    final String rest = matcher.group("rest");
    final Matcher bracketed = BRACKETED_LOGGER.matcher(rest);
    if (bracketed.matches()) {
      return Optional.of(
          start(
              localTime(matcher),
              matcher,
              bracketed.group("logger"),
              bracketed.group("message")));
    }
    final Matcher named = NAMED_LOGGER.matcher(rest);
    if (named.matches()) {
      return Optional.of(
          start(localTime(matcher), matcher, named.group("logger"), named.group("message")));
    }
    return Optional.of(start(localTime(matcher), matcher, ROOT_LOGGER, rest));
  }

  private Optional<LogLine> basicConfig(final String line) {
    final Matcher matcher = BASIC_CONFIG.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(
        start(clock.instant(), matcher, matcher.group("logger"), matcher.group("message")));
  }

  private Optional<LogLine> uvicorn(final String line) {
    final Matcher matcher = UVICORN.matcher(line);
    if (!matcher.matches() || !isUvicornAligned(matcher)) {
      return Optional.empty();
    }
    return Optional.of(start(clock.instant(), matcher, UVICORN_LOGGER, matcher.group("message")));
  }

  private Optional<LogLine> gunicorn(final String line) {
    final Matcher matcher = GUNICORN.matcher(line);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    final Instant time =
        LogTimes.parseLocal(matcher.group("date"), matcher.group("time"))
            .toInstant(ZoneOffset.of(matcher.group("offset")));
    return Optional.of(start(time, matcher, GUNICORN_LOGGER, matcher.group("message")));
  }

  private static boolean mayStart(final String line) {
    if (line.isEmpty()) {
      return false;
    }
    final char first = line.charAt(0);
    return Character.isDigit(first)
        || first == GUNICORN_START
        || LEVEL_INITIALS.indexOf(first) >= 0;
  }

  private static boolean isUvicornAligned(final Matcher matcher) {
    return matcher.group("level").length() + matcher.group("padding").length()
        == UVICORN_LEVEL_WIDTH;
  }

  private Instant localTime(final Matcher matcher) {
    return LogTimes.atCollectorZone(
        LogTimes.parseLocal(matcher.group("date"), matcher.group("time")), clock);
  }

  private static LogLine start(
      final Instant time, final Matcher matcher, final String logger, final String message) {
    return new LogLine.Start(time, LogLevels.fromName(matcher.group("level")), logger, message);
  }
}
