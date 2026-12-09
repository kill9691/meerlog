package io.monitor.collector;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class JvmLogFormat implements LogFormat {

  private static final String NAME = "JVM";

  private static final Pattern SPRING_BOOT_LOG_START =
      Pattern.compile(
          "^(?<date>\\d{4}-\\d{2}-\\d{2})[T ](?<time>\\d{2}:\\d{2}:\\d{2}\\.\\d{3})"
              + "(?<offset>Z|[+-]\\d{2}:\\d{2})?"
              + "\\s+(?<level>TRACE|DEBUG|INFO|WARN|ERROR)\\s+\\d+ --- "
              + "(?:\\[[^\\]]*\\]\\s*)+(?<logger>\\S+)\\s*:\\s?(?<message>.*)$");

  private static final Pattern LOGBACK_LOG_START =
      Pattern.compile(
          "^(?:(?<date>\\d{4}-\\d{2}-\\d{2})[T ])?(?<time>\\d{2}:\\d{2}:\\d{2}[.,]\\d{3})"
              + "\\s+\\[[^\\]]*\\]\\s+(?<level>TRACE|DEBUG|INFO|WARNING|WARN|ERROR|CRITICAL|FATAL)"
              + "\\s+(?<logger>\\S+)\\s+-\\s?(?<message>.*)$");

  private final Clock clock;

  JvmLogFormat(final Clock clock) {
    this.clock = clock;
  }

  @Override
  public String name() {
    return NAME;
  }

  @Override
  public LogLine read(final String line) {
    if (line.isEmpty() || !Character.isDigit(line.charAt(0))) {
      return LogLine.CONTINUATION;
    }
    final Matcher springBoot = SPRING_BOOT_LOG_START.matcher(line);
    if (springBoot.matches()) {
      return new LogLine.Start(
          springBootTime(springBoot),
          springBoot.group("level"),
          springBoot.group("logger"),
          springBoot.group("message"));
    }
    final Matcher logback = LOGBACK_LOG_START.matcher(line);
    if (logback.matches()) {
      return new LogLine.Start(
          logbackTime(logback),
          LogLevels.fromName(logback.group("level")),
          logback.group("logger"),
          logback.group("message"));
    }
    return LogLine.CONTINUATION;
  }

  private Instant springBootTime(final Matcher start) {
    final String dateTime = start.group("date") + "T" + start.group("time");
    final String offset = start.group("offset");
    if (offset == null) {
      return LogTimes.atCollectorZone(LocalDateTime.parse(dateTime), clock);
    }
    return OffsetDateTime.parse(dateTime + offset).toInstant();
  }

  private Instant logbackTime(final Matcher start) {
    final String date = start.group("date");
    if (date == null) {
      return LogTimes.todayAt(start.group("time"), clock);
    }
    return LogTimes.atCollectorZone(LogTimes.parseLocal(date, start.group("time")), clock);
  }
}
