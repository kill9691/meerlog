package io.monitor.collector;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.regex.Matcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class CustomLogFormat implements LogFormat {

  static final String NAME = "CUSTOM";
  static final Duration LINE_TIME_LIMIT = Duration.ofMillis(50);
  static final int TIMEOUTS_TO_STOP = 3;
  static final Duration TIMEOUT_WINDOW = Duration.ofSeconds(5);

  private static final Logger log = LoggerFactory.getLogger(CustomLogFormat.class);
  private static final int MAX_REPORTED_CHARS = 200;
  private static final String TIMED_OUT = "줄당 시간 제한을 넘어";
  private static final String STACK_OVERFLOW = "정규식 재귀가 너무 깊어";

  private final LogFormatSyntax.Compiled compiled;
  private final String app;
  private final Clock clock;
  private final Deque<Long> timeoutNanos = new ArrayDeque<>();
  private volatile boolean stopped;
  private boolean timeoutReported;

  CustomLogFormat(final LogFormatSyntax.Compiled compiled, final String app, final Clock clock) {
    this.compiled = compiled;
    this.app = app;
    this.clock = clock;
  }

  static CustomLogFormat compile(final String format, final String app, final Clock clock)
      throws InvalidLogFormatException {
    return new CustomLogFormat(LogFormatSyntax.compile(format), app, clock);
  }

  @Override
  public String name() {
    return NAME;
  }

  boolean stopped() {
    return stopped;
  }

  @Override
  public LogLine read(final String line) {
    if (stopped || line.isBlank()) {
      return LogLine.CONTINUATION;
    }
    final Matcher matcher = compiled.pattern().matcher(new TimeLimitedText(line, LINE_TIME_LIMIT));
    try {
      if (!matcher.lookingAt()) {
        return LogLine.CONTINUATION;
      }
    } catch (final TimeLimitedText.TimedOut timedOut) {
      failed(line, TIMED_OUT);
      return LogLine.CONTINUATION;
    } catch (final StackOverflowError tooDeep) {
      failed(line, STACK_OVERFLOW);
      return LogLine.CONTINUATION;
    }
    return toStart(matcher).map(LogLine.class::cast).orElse(LogLine.CONTINUATION);
  }

  private Optional<LogLine.Start> toStart(final Matcher matcher) {
    final Optional<String> level = level(matcher);
    if (level.isEmpty()) {
      return Optional.empty();
    }
    final Optional<Instant> time = time(matcher);
    if (time.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new LogLine.Start(time.get(), level.get(), logger(matcher), message(matcher)));
  }

  private Optional<String> level(final Matcher matcher) {
    final String level = group(matcher, compiled.hasLevel(), LogFormatSyntax.LEVEL_GROUP);
    if (level == null || level.isBlank()) {
      return Optional.of(LogLevels.defaultLevel());
    }
    if (compiled.regexMode()) {
      return Optional.of(LogLevels.fromName(level));
    }
    return LogLevels.fromKnownNameOrInitial(level);
  }

  private Optional<Instant> time(final Matcher matcher) {
    final String time = group(matcher, compiled.hasTime(), LogFormatSyntax.TIME_GROUP);
    if (time == null || time.isBlank()) {
      return Optional.of(clock.instant());
    }
    final Optional<Instant> parsed = parseTime(time);
    if (compiled.regexMode()) {
      return parsed.or(() -> Optional.of(clock.instant()));
    }
    return parsed;
  }

  private Optional<Instant> parseTime(final String time) {
    final Optional<DateTimeFormatter> timeFormat = compiled.timeFormat();
    if (timeFormat.isEmpty()) {
      return AutoLogTime.parse(time, clock);
    }
    try {
      return Optional.of(LogTimes.resolve(timeFormat.get().parse(time), clock));
    } catch (final DateTimeException | ArithmeticException notTime) {
      return Optional.empty();
    }
  }

  private String logger(final Matcher matcher) {
    final String logger = group(matcher, compiled.hasLogger(), LogFormatSyntax.LOGGER_GROUP);
    if (logger == null || logger.isBlank()) {
      return app;
    }
    return logger;
  }

  private static String message(final Matcher matcher) {
    final String message = matcher.group(LogFormatSyntax.MESSAGE_GROUP);
    if (message == null) {
      return "";
    }
    return message;
  }

  private static String group(final Matcher matcher, final boolean present, final String name) {
    if (!present) {
      return null;
    }
    return matcher.group(name);
  }

  private synchronized void failed(final String line, final String reason) {
    final long now = System.nanoTime();
    timeoutNanos.addLast(now);
    while (now - timeoutNanos.peekFirst() > TIMEOUT_WINDOW.toNanos()) {
      timeoutNanos.removeFirst();
    }
    if (!timeoutReported) {
      timeoutReported = true;
      log.warn(
          "{} 앱 로그 형식 검사가 {} 그 줄은 형식에 맞지 않는 것으로 봅니다: {}",
          app,
          reason,
          abbreviate(line));
    }
    if (timeoutNanos.size() >= TIMEOUTS_TO_STOP && !stopped) {
      stopped = true;
      log.warn(
          "{} 앱 로그 형식 검사가 {}초 안에 {}번 실패해 형식을 멈추고 자동 감지로 읽습니다",
          app,
          TIMEOUT_WINDOW.toSeconds(),
          TIMEOUTS_TO_STOP);
    }
  }

  private static String abbreviate(final String line) {
    if (line.length() <= MAX_REPORTED_CHARS) {
      return line;
    }
    return line.substring(0, MAX_REPORTED_CHARS) + "...";
  }
}
