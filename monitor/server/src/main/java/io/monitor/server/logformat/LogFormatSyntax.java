package io.monitor.server.logformat;

import io.monitor.server.logformat.CompiledLogFormat.LevelField;
import io.monitor.server.logformat.CompiledLogFormat.TimeField;
import io.monitor.server.logformat.CompiledLogFormat.TimeKind;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class LogFormatSyntax {

  public static final int MAX_LENGTH = 1000;
  public static final String REGEX_PREFIX = "regex:";

  private static final char OPEN = '{';
  private static final char CLOSE = '}';
  private static final String ANYTHING = "*";
  private static final String TIME_PATTERN_PREFIX = CompiledLogFormat.TIME + ":";
  private static final String WHITESPACE = "\\s+";
  private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");

  private LogFormatSyntax() {}

  public static CompiledLogFormat compile(final String format) throws InvalidLogFormatException {
    if (format.length() > MAX_LENGTH) {
      throw new InvalidLogFormatException(LogFormatProblem.TOO_LONG);
    }
    if (format.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidLogFormatException(LogFormatProblem.CONTROL_CHAR);
    }
    if (format.startsWith(REGEX_PREFIX)) {
      return compileRegex(format.substring(REGEX_PREFIX.length()));
    }
    return new PlaceholderCompiler(format).compile();
  }

  private static CompiledLogFormat compileRegex(final String regex)
      throws InvalidLogFormatException {
    final Pattern pattern;
    try {
      pattern = Pattern.compile(regex);
    } catch (final PatternSyntaxException e) {
      throw new InvalidLogFormatException(
          LogFormatProblem.REGEX_INVALID, e.getDescription() + " (index " + e.getIndex() + ")");
    }
    final Map<String, Integer> groups = pattern.namedGroups();
    if (!groups.containsKey(CompiledLogFormat.MESSAGE)) {
      throw new InvalidLogFormatException(LogFormatProblem.REGEX_MESSAGE_GROUP_MISSING);
    }
    return new CompiledLogFormat(
        pattern,
        regexTimeField(groups.containsKey(CompiledLogFormat.TIME)),
        regexLevelField(groups.containsKey(CompiledLogFormat.LEVEL)),
        groups.containsKey(CompiledLogFormat.LOGGER));
  }

  private static TimeField regexTimeField(final boolean hasTime) {
    if (hasTime) {
      return new TimeField(TimeKind.AUTO, null, false);
    }
    return TimeField.none();
  }

  private static LevelField regexLevelField(final boolean hasLevel) {
    if (hasLevel) {
      return LevelField.ANY;
    }
    return LevelField.NONE;
  }

  private static final class PlaceholderCompiler {

    private final String format;
    private final StringBuilder regex = new StringBuilder();
    private final StringBuilder literal = new StringBuilder();
    private final Set<String> seen = new HashSet<>();
    private TimeField timeField = TimeField.none();
    private LevelField levelField = LevelField.NONE;
    private boolean hasLogger;
    private int index;

    private PlaceholderCompiler(final String format) {
      this.format = format;
    }

    private CompiledLogFormat compile() throws InvalidLogFormatException {
      while (index < format.length()) {
        step();
      }
      flushLiteral();
      if (!seen.contains(CompiledLogFormat.MESSAGE)) {
        throw new InvalidLogFormatException(LogFormatProblem.MESSAGE_MISSING);
      }
      return new CompiledLogFormat(
          Pattern.compile(regex.toString()), timeField, levelField, hasLogger);
    }

    private void step() throws InvalidLogFormatException {
      final char current = format.charAt(index);
      if (isDoubled(current, OPEN) || isDoubled(current, CLOSE)) {
        literal.append(current);
        index += 2;
        return;
      }
      if (current == OPEN) {
        final int close = format.indexOf(CLOSE, index + 1);
        if (close < 0) {
          throw new InvalidLogFormatException(LogFormatProblem.UNCLOSED_BRACE);
        }
        flushLiteral();
        placeholder(format.substring(index + 1, close));
        index = close + 1;
        return;
      }
      if (Character.isWhitespace(current)) {
        flushLiteral();
        regex.append(WHITESPACE);
        while (index < format.length() && Character.isWhitespace(format.charAt(index))) {
          index++;
        }
        return;
      }
      literal.append(current);
      index++;
    }

    private boolean isDoubled(final char current, final char brace) {
      return current == brace
          && index + 1 < format.length()
          && format.charAt(index + 1) == brace;
    }

    private void flushLiteral() {
      if (!literal.isEmpty()) {
        regex.append(Pattern.quote(literal.toString()));
        literal.setLength(0);
      }
    }

    private void placeholder(final String name) throws InvalidLogFormatException {
      if (ANYTHING.equals(name)) {
        regex.append(".*?");
        return;
      }
      if (name.startsWith(TIME_PATTERN_PREFIX)) {
        markSeen(CompiledLogFormat.TIME);
        timePattern(name.substring(TIME_PATTERN_PREFIX.length()));
        return;
      }
      switch (name) {
        case CompiledLogFormat.MESSAGE -> {
          if (!seen.add(CompiledLogFormat.MESSAGE)) {
            throw new InvalidLogFormatException(LogFormatProblem.MESSAGE_DUPLICATE);
          }
          regex.append("(?<message>.*)");
        }
        case CompiledLogFormat.TIME -> {
          markSeen(CompiledLogFormat.TIME);
          timeField = new TimeField(TimeKind.AUTO, null, true);
          regex.append("(?<time>").append(LogFormatTimes.AUTO_REGEX).append(')');
        }
        case CompiledLogFormat.LEVEL -> {
          markSeen(CompiledLogFormat.LEVEL);
          levelField = LevelField.KNOWN_ONLY;
          regex.append("(?<level>[A-Za-z]+)");
        }
        case CompiledLogFormat.LOGGER -> {
          markSeen(CompiledLogFormat.LOGGER);
          hasLogger = true;
          regex.append("(?<logger>\\S+)");
        }
        default -> throw new InvalidLogFormatException(LogFormatProblem.UNKNOWN_PLACEHOLDER, name);
      }
    }

    private void markSeen(final String name) throws InvalidLogFormatException {
      if (!seen.add(name)) {
        throw new InvalidLogFormatException(LogFormatProblem.DUPLICATE_PLACEHOLDER, name);
      }
    }

    private void timePattern(final String pattern) throws InvalidLogFormatException {
      if (pattern.isBlank()) {
        throw new InvalidLogFormatException(LogFormatProblem.TIME_PATTERN_INVALID);
      }
      final DateTimeFormatter formatter;
      try {
        formatter = DateTimeFormatter.ofPattern(pattern, Locale.ROOT);
      } catch (final IllegalArgumentException e) {
        throw new InvalidLogFormatException(
            LogFormatProblem.TIME_PATTERN_INVALID, e.getMessage());
      }
      timeField = new TimeField(TimeKind.PATTERN, formatter, true);
      regex.append("(?<time>\\S+?");
      final long gaps = WHITESPACE_RUN.matcher(pattern.strip()).results().count();
      if (gaps > 0) {
        regex.append("(?:\\s+\\S+?){").append(gaps).append('}');
      }
      regex.append(')');
    }
  }
}
