package io.monitor.collector;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class JsonLogFormat implements LogFormat {

  private static final String NAME = "JSON";
  private static final String DEFAULT_LOGGER = "json";
  private static final char OBJECT_START = '{';
  private static final char OBJECT_END = '}';
  private static final char PATH_SEPARATOR = '.';
  private static final int SECOND_NANO_DIGITS = 9;
  private static final int MILLI_NANO_DIGITS = 6;
  private static final int MICRO_NANO_DIGITS = 3;
  private static final BigDecimal EPOCH_SECONDS_BELOW = new BigDecimal("1e11");
  private static final BigDecimal EPOCH_MILLIS_BELOW = new BigDecimal("1e14");
  private static final BigDecimal EPOCH_MICROS_BELOW = new BigDecimal("1e17");
  private static final BigDecimal EPOCH_NANOS_BELOW = new BigDecimal("9e18");
  private static final Duration MAX_PAST = Duration.ofDays(365);
  private static final Duration MAX_FUTURE = Duration.ofDays(1);
  private static final Pattern DATE_TIME_SPACE = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}) ");

  private static final List<String> TIME_FIELDS =
      List.of("@timestamp", "timestamp", "time", "ts", "@t", "t", "date", "datetime");
  private static final List<String> LEVEL_FIELDS =
      List.of("level_name", "level", "log.level", "severity", "levelname", "lvl", "@l");
  private static final List<String> MESSAGE_FIELDS =
      List.of("message", "msg", "@m", "@mt", "event", "short_message");
  private static final List<String> LOGGER_FIELDS =
      List.of(
          "logger",
          "logger_name",
          "log.logger",
          "loggerName",
          "name",
          "SourceContext",
          "caller",
          "channel");
  private static final List<String> STACK_FIELDS =
      List.of(
          "stack_trace",
          "stacktrace",
          "error.stack_trace",
          "exception",
          "exc_info",
          "@x",
          "err.stack",
          "error.stack",
          "stack",
          "full_message",
          "context.exception");
  private static final List<String> NESTED_STACK_FIELDS =
      List.of("stack", "stack_trace", "stacktrace");

  private static final String EXCEPTION_CLASS = "class";
  private static final String EXCEPTION_MESSAGE = "message";
  private static final String EXCEPTION_FILE = "file";
  private static final String EXCEPTION_TRACE = "trace";
  private static final String PHP_STACK_HEADER = "Stack trace:";
  private static final String PHP_INTERNAL_FRAME = "internal[call]:0";
  private static final Pattern PHP_FRAME_LOCATION =
      Pattern.compile("^(?<path>.+):(?<line>\\d+)$");

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final Clock clock;

  JsonLogFormat(final Clock clock) {
    this.clock = clock;
  }

  @Override
  public String name() {
    return NAME;
  }

  @Override
  public LogLine read(final String line) {
    return parseObject(line).map(this::toLogLine).orElse(LogLine.CONTINUATION);
  }

  private LogLine toLogLine(final JsonNode root) {
    final Optional<String> message = firstText(root, MESSAGE_FIELDS);
    final Optional<String> stack = firstStack(root);
    if (message.isEmpty() && stack.isEmpty()) {
      return LogLine.IGNORED;
    }
    return new LogLine.Start(
        time(root),
        level(root),
        firstText(root, LOGGER_FIELDS).orElse(DEFAULT_LOGGER),
        truncate(joinMessage(message, stack)));
  }

  private static Optional<JsonNode> parseObject(final String line) {
    if (!looksLikeObject(line)) {
      return Optional.empty();
    }
    try {
      return Optional.of(MAPPER.readTree(line)).filter(JsonNode::isObject);
    } catch (final JacksonException notJson) {
      return Optional.empty();
    }
  }

  private static boolean looksLikeObject(final String line) {
    int first = 0;
    while (first < line.length() && Character.isWhitespace(line.charAt(first))) {
      first++;
    }
    int last = line.length() - 1;
    while (last > first && Character.isWhitespace(line.charAt(last))) {
      last--;
    }
    return last > first && line.charAt(first) == OBJECT_START && line.charAt(last) == OBJECT_END;
  }

  private Instant time(final JsonNode root) {
    for (final String field : TIME_FIELDS) {
      final Optional<Instant> time = find(root, field).flatMap(this::parseTime);
      if (time.isPresent()) {
        return time.get();
      }
    }
    return clock.instant();
  }

  private Optional<Instant> parseTime(final JsonNode node) {
    return parseAnyTime(node).filter(this::isPlausible);
  }

  private Optional<Instant> parseAnyTime(final JsonNode node) {
    if (node.isNumber()) {
      return decimal(node).flatMap(JsonLogFormat::epochTime);
    }
    if (node.isString()) {
      return parseIsoTime(node.stringValue());
    }
    return Optional.empty();
  }

  private boolean isPlausible(final Instant time) {
    final Instant now = clock.instant();
    return time.isAfter(now.minus(MAX_PAST)) && time.isBefore(now.plus(MAX_FUTURE));
  }

  private static Optional<BigDecimal> decimal(final JsonNode node) {
    try {
      return Optional.of(node.decimalValue());
    } catch (final RuntimeException notFinite) {
      return Optional.empty();
    }
  }

  private static Optional<Instant> epochTime(final BigDecimal value) {
    if (value.abs().compareTo(EPOCH_NANOS_BELOW) >= 0) {
      return Optional.empty();
    }
    try {
      final long nanos =
          value
              .movePointRight(nanoDigits(value.abs()))
              .setScale(0, RoundingMode.DOWN)
              .longValueExact();
      return Optional.of(Instant.EPOCH.plusNanos(nanos));
    } catch (final ArithmeticException outOfRange) {
      return Optional.empty();
    }
  }

  private static int nanoDigits(final BigDecimal abs) {
    if (abs.compareTo(EPOCH_SECONDS_BELOW) < 0) {
      return SECOND_NANO_DIGITS;
    }
    if (abs.compareTo(EPOCH_MILLIS_BELOW) < 0) {
      return MILLI_NANO_DIGITS;
    }
    if (abs.compareTo(EPOCH_MICROS_BELOW) < 0) {
      return MICRO_NANO_DIGITS;
    }
    return 0;
  }

  private Optional<Instant> parseIsoTime(final String text) {
    final String iso = DATE_TIME_SPACE.matcher(text.strip()).replaceFirst("$1T").replace(',', '.');
    try {
      return Optional.of(OffsetDateTime.parse(iso).toInstant());
    } catch (final DateTimeException withoutOffset) {
      return parseLocalIsoTime(iso);
    }
  }

  private Optional<Instant> parseLocalIsoTime(final String iso) {
    try {
      return Optional.of(LogTimes.atCollectorZone(LocalDateTime.parse(iso), clock));
    } catch (final DateTimeException notIso) {
      return Optional.empty();
    }
  }

  private static String level(final JsonNode root) {
    for (final String field : LEVEL_FIELDS) {
      final Optional<String> level = find(root, field).flatMap(JsonLogFormat::toLevel);
      if (level.isPresent()) {
        return level.get();
      }
    }
    return LogLevels.defaultLevel();
  }

  private static Optional<String> toLevel(final JsonNode node) {
    if (node.isString()) {
      return Optional.of(LogLevels.fromName(node.stringValue()));
    }
    if (node.isIntegralNumber()) {
      return Optional.of(LogLevels.fromNumber(node.longValue()));
    }
    return Optional.empty();
  }

  private static Optional<String> firstStack(final JsonNode root) {
    for (final String field : STACK_FIELDS) {
      final Optional<String> stack = find(root, field).flatMap(JsonLogFormat::toStack);
      if (stack.isPresent()) {
        return stack;
      }
    }
    return Optional.empty();
  }

  private static Optional<String> toStack(final JsonNode node) {
    if (node.isObject()) {
      return firstText(node, NESTED_STACK_FIELDS).or(() -> phpException(node));
    }
    return text(node);
  }

  private static Optional<String> phpException(final JsonNode exception) {
    final Optional<String> type = text(exception.get(EXCEPTION_CLASS));
    final Optional<String> message = textOrEmpty(exception.get(EXCEPTION_MESSAGE));
    if (type.isEmpty() || message.isEmpty()) {
      return Optional.empty();
    }
    final StringBuilder stack = new StringBuilder(type.get()).append(": ").append(message.get());
    text(exception.get(EXCEPTION_FILE)).ifPresent(file -> stack.append(" in ").append(file));
    appendPhpTrace(exception.get(EXCEPTION_TRACE), stack);
    return Optional.of(stack.toString());
  }

  private static void appendPhpTrace(final JsonNode trace, final StringBuilder stack) {
    if (trace == null || !trace.isArray() || trace.isEmpty()) {
      return;
    }
    stack.append('\n').append(PHP_STACK_HEADER);
    int index = 0;
    for (final JsonNode frame : trace) {
      final Optional<String> location = text(frame);
      if (location.isPresent()) {
        stack.append("\n#").append(index).append(' ').append(phpFrame(location.get()));
        index++;
      }
    }
  }

  private static String phpFrame(final String location) {
    if (location.equals(PHP_INTERNAL_FRAME)) {
      return location;
    }
    final Matcher matcher = PHP_FRAME_LOCATION.matcher(location);
    if (!matcher.matches()) {
      return location;
    }
    return matcher.group("path") + "(" + matcher.group("line") + ")";
  }

  private static Optional<String> textOrEmpty(final JsonNode node) {
    if (node != null && node.isString()) {
      return Optional.of(node.stringValue());
    }
    return Optional.empty();
  }

  private static Optional<String> firstText(final JsonNode root, final List<String> fields) {
    for (final String field : fields) {
      final Optional<String> text = find(root, field).flatMap(JsonLogFormat::text);
      if (text.isPresent()) {
        return text;
      }
    }
    return Optional.empty();
  }

  private static Optional<String> text(final JsonNode node) {
    if (node != null && node.isString()) {
      return Optional.of(node.stringValue()).filter(text -> !text.isBlank());
    }
    return Optional.empty();
  }

  private static Optional<JsonNode> find(final JsonNode node, final String path) {
    final JsonNode direct = node.get(path);
    if (direct != null && !direct.isNull()) {
      return Optional.of(direct);
    }
    int separator = path.indexOf(PATH_SEPARATOR);
    while (separator > 0) {
      final JsonNode parent = node.get(path.substring(0, separator));
      if (parent != null && parent.isObject()) {
        final Optional<JsonNode> nested = find(parent, path.substring(separator + 1));
        if (nested.isPresent()) {
          return nested;
        }
      }
      separator = path.indexOf(PATH_SEPARATOR, separator + 1);
    }
    return Optional.empty();
  }

  private static String joinMessage(final Optional<String> message, final Optional<String> stack) {
    final Optional<String> trace = stack.map(String::stripTrailing);
    if (message.isEmpty()) {
      return trace.orElseThrow();
    }
    return trace.map(lines -> message.get() + "\n" + lines).orElse(message.get());
  }

  private static String truncate(final String message) {
    if (message.length() > LogParser.MAX_MESSAGE_CHARS) {
      return message.substring(0, LogParser.MAX_MESSAGE_CHARS);
    }
    return message;
  }
}
