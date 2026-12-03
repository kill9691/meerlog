package io.monitor.collector;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class LogParser {

  private static final Logger log = LoggerFactory.getLogger(LogParser.class);
  private static final int MAX_MESSAGE_CHARS = 100_000;

  private static final Pattern SPRING_BOOT_LOG_START =
      Pattern.compile(
          "^(?<date>\\d{4}-\\d{2}-\\d{2})[T ](?<time>\\d{2}:\\d{2}:\\d{2}\\.\\d{3})"
              + "(?<offset>Z|[+-]\\d{2}:\\d{2})?"
              + "\\s+(?<level>TRACE|DEBUG|INFO|WARN|ERROR)\\s+\\d+ --- "
              + "(?:\\[[^\\]]*\\]\\s*)+(?<logger>\\S+)\\s*:\\s?(?<message>.*)$");

  private Instant time;
  private String level;
  private String logger;
  private StringBuilder openMessage;
  private boolean unknownFormatReported;

  void add(final String line, final List<LogEvent> completed) {
    final Matcher start = SPRING_BOOT_LOG_START.matcher(line);
    if (start.matches()) {
      flush(completed);
      time = parseTime(start);
      level = start.group("level");
      logger = start.group("logger");
      openMessage = new StringBuilder(start.group("message"));
    } else if (openMessage != null) {
      appendContinuation(line);
    } else {
      reportUnknownFormatOnce(line);
    }
  }

  void flush(final List<LogEvent> completed) {
    if (openMessage != null) {
      completed.add(new LogEvent(time, level, logger, openMessage.toString()));
      openMessage = null;
    }
  }

  private static Instant parseTime(final Matcher start) {
    final String dateTime = start.group("date") + "T" + start.group("time");
    final String offset = start.group("offset");
    if (offset == null) {
      return LocalDateTime.parse(dateTime).atZone(ZoneId.systemDefault()).toInstant();
    }
    return OffsetDateTime.parse(dateTime + offset).toInstant();
  }

  private void appendContinuation(final String line) {
    if (openMessage.length() + line.length() < MAX_MESSAGE_CHARS) {
      openMessage.append('\n').append(line);
    }
  }

  private void reportUnknownFormatOnce(final String line) {
    if (!unknownFormatReported && !line.isBlank()) {
      unknownFormatReported = true;
      log.warn("로그 형식이 맞지 않는 줄은 건너뜁니다: {}", line);
    }
  }
}
