package io.monitor.server.logformat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CompiledLogFormat {

  public static final Duration LINE_TIME_LIMIT = Duration.ofMillis(50);

  private static final Logger log = LoggerFactory.getLogger(CompiledLogFormat.class);

  static final String TIME = "time";
  static final String LEVEL = "level";
  static final String LOGGER = "logger";
  static final String MESSAGE = "message";

  private final Pattern pattern;
  private final TimeField timeField;
  private final LevelField levelField;
  private final boolean hasLogger;

  CompiledLogFormat(
      final Pattern pattern,
      final TimeField timeField,
      final LevelField levelField,
      final boolean hasLogger) {
    this.pattern = pattern;
    this.timeField = timeField;
    this.levelField = levelField;
    this.hasLogger = hasLogger;
  }

  public Optional<ParsedLogLine> parse(
      final String line, final Clock clock, final Duration timeLimit) {
    if (line.isBlank()) {
      return Optional.empty();
    }
    final Matcher matcher =
        pattern.matcher(new DeadlineCharSequence(line, System.nanoTime() + timeLimit.toNanos()));
    if (!lookingAt(matcher, line)) {
      return Optional.empty();
    }
    final Optional<String> level = levelOf(matcher);
    if (level.isEmpty()) {
      return Optional.empty();
    }
    final Optional<String> timeText = timeTextOf(matcher);
    final Optional<Instant> time = timeText.flatMap(text -> parseTime(text, clock));
    if (timeText.isPresent() && time.isEmpty() && timeField.required()) {
      return Optional.empty();
    }
    return Optional.of(
        new ParsedLogLine(
            time.orElse(null), level.get(), loggerOf(matcher), matcher.group(MESSAGE)));
  }

  private static boolean lookingAt(final Matcher matcher, final String line) {
    try {
      return matcher.lookingAt();
    } catch (final StackOverflowError e) {
      log.warn(
          "로그 형식 검사가 스택을 넘어 시작 줄이 아닌 것으로 처리합니다 (줄 길이 {})", line.length());
      throw new LogFormatTimeoutException();
    }
  }

  private Optional<String> levelOf(final Matcher matcher) {
    if (levelField == LevelField.NONE) {
      return Optional.of(LogFormatLevels.INFO);
    }
    final String word = matcher.group(LEVEL);
    if (word == null) {
      return Optional.of(LogFormatLevels.INFO);
    }
    if (levelField == LevelField.KNOWN_ONLY) {
      return LogFormatLevels.fromKnown(word);
    }
    return Optional.of(LogFormatLevels.fromKnown(word).orElse(LogFormatLevels.INFO));
  }

  private Optional<String> timeTextOf(final Matcher matcher) {
    if (timeField.kind() == TimeKind.NONE) {
      return Optional.empty();
    }
    return Optional.ofNullable(matcher.group(TIME));
  }

  private Optional<Instant> parseTime(final String text, final Clock clock) {
    if (timeField.kind() == TimeKind.PATTERN) {
      return LogFormatTimes.parsePattern(timeField.formatter(), text, clock);
    }
    return LogFormatTimes.parseAuto(text, clock);
  }

  private String loggerOf(final Matcher matcher) {
    if (!hasLogger) {
      return null;
    }
    return matcher.group(LOGGER);
  }

  enum LevelField {
    NONE,
    KNOWN_ONLY,
    ANY
  }

  enum TimeKind {
    NONE,
    AUTO,
    PATTERN
  }

  record TimeField(TimeKind kind, DateTimeFormatter formatter, boolean required) {

    static TimeField none() {
      return new TimeField(TimeKind.NONE, null, false);
    }
  }
}
