package io.monitor.collector;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

final class LogFormatSyntax {

  static final int MAX_LENGTH = 1_000;
  static final String REGEX_PREFIX = "regex:";
  static final String TIME_GROUP = "time";
  static final String LEVEL_GROUP = "level";
  static final String LOGGER_GROUP = "logger";
  static final String MESSAGE_GROUP = "message";

  private static final String ANY = "*";
  private static final String TIME_PATTERN_PREFIX = TIME_GROUP + ":";
  private static final char OPEN = '{';
  private static final char CLOSE = '}';
  private static final String WHITESPACE = "\\s+";
  private static final String NON_SPACE = "\\S+?";
  private static final String LEVEL_REGEX = "[A-Za-z]+";
  private static final String LOGGER_REGEX = "\\S+";
  private static final String MESSAGE_REGEX = ".*";
  private static final String ANY_REGEX = ".*?";

  record Compiled(
      Pattern pattern,
      boolean regexMode,
      Optional<DateTimeFormatter> timeFormat,
      boolean hasTime,
      boolean hasLevel,
      boolean hasLogger) {}

  private LogFormatSyntax() {}

  static Compiled compile(final String format) throws InvalidLogFormatException {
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

  private static Compiled compileRegex(final String regex) throws InvalidLogFormatException {
    final Pattern pattern;
    try {
      pattern = Pattern.compile(regex);
    } catch (final PatternSyntaxException e) {
      throw new InvalidLogFormatException(LogFormatProblem.REGEX_INVALID, e.getDescription());
    }
    final Set<String> groups = pattern.namedGroups().keySet();
    if (!groups.contains(MESSAGE_GROUP)) {
      throw new InvalidLogFormatException(LogFormatProblem.REGEX_MESSAGE_GROUP_MISSING);
    }
    return new Compiled(
        pattern,
        true,
        Optional.empty(),
        groups.contains(TIME_GROUP),
        groups.contains(LEVEL_GROUP),
        groups.contains(LOGGER_GROUP));
  }

  private static final class PlaceholderCompiler {

    private final String format;
    private final StringBuilder regex = new StringBuilder();
    private final StringBuilder literal = new StringBuilder();
    private final Set<String> used = new HashSet<>();
    private DateTimeFormatter timeFormat;

    private PlaceholderCompiler(final String format) {
      this.format = format;
    }

    private Compiled compile() throws InvalidLogFormatException {
      int index = 0;
      while (index < format.length()) {
        index = readNext(index);
      }
      flushLiteral();
      if (!used.contains(MESSAGE_GROUP)) {
        throw new InvalidLogFormatException(LogFormatProblem.MESSAGE_MISSING);
      }
      return new Compiled(
          Pattern.compile(regex.toString()),
          false,
          Optional.ofNullable(timeFormat),
          used.contains(TIME_GROUP),
          used.contains(LEVEL_GROUP),
          used.contains(LOGGER_GROUP));
    }

    private int readNext(final int index) throws InvalidLogFormatException {
      final char current = format.charAt(index);
      if (current == OPEN && isDoubled(index, OPEN)) {
        literal.append(OPEN);
        return index + 2;
      }
      if (current == CLOSE && isDoubled(index, CLOSE)) {
        literal.append(CLOSE);
        return index + 2;
      }
      if (current == OPEN) {
        return readPlaceholder(index);
      }
      if (Character.isWhitespace(current)) {
        return readWhitespace(index);
      }
      literal.append(current);
      return index + 1;
    }

    private boolean isDoubled(final int index, final char brace) {
      return index + 1 < format.length() && format.charAt(index + 1) == brace;
    }

    private int readWhitespace(final int index) {
      flushLiteral();
      int end = index;
      while (end < format.length() && Character.isWhitespace(format.charAt(end))) {
        end++;
      }
      regex.append(WHITESPACE);
      return end;
    }

    private int readPlaceholder(final int index) throws InvalidLogFormatException {
      final int close = format.indexOf(CLOSE, index + 1);
      if (close < 0) {
        throw new InvalidLogFormatException(LogFormatProblem.UNCLOSED_BRACE);
      }
      flushLiteral();
      addPlaceholder(format.substring(index + 1, close));
      return close + 1;
    }

    private void addPlaceholder(final String name) throws InvalidLogFormatException {
      if (name.equals(ANY)) {
        regex.append(ANY_REGEX);
        return;
      }
      final String group = groupName(name);
      if (!used.add(group)) {
        throw new InvalidLogFormatException(duplicateProblem(group));
      }
      regex.append("(?<").append(group).append('>').append(groupRegex(name)).append(')');
    }

    private static String groupName(final String name) throws InvalidLogFormatException {
      if (name.startsWith(TIME_PATTERN_PREFIX)) {
        return TIME_GROUP;
      }
      return switch (name) {
        case TIME_GROUP, LEVEL_GROUP, LOGGER_GROUP, MESSAGE_GROUP -> name;
        default -> throw new InvalidLogFormatException(LogFormatProblem.UNKNOWN_PLACEHOLDER, name);
      };
    }

    private static LogFormatProblem duplicateProblem(final String group) {
      if (group.equals(MESSAGE_GROUP)) {
        return LogFormatProblem.MESSAGE_DUPLICATE;
      }
      return LogFormatProblem.DUPLICATE_PLACEHOLDER;
    }

    private String groupRegex(final String name) throws InvalidLogFormatException {
      if (name.startsWith(TIME_PATTERN_PREFIX)) {
        final String timePattern = name.substring(TIME_PATTERN_PREFIX.length());
        timeFormat = timeFormatter(timePattern);
        return timeRegex(timePattern);
      }
      return switch (name) {
        case TIME_GROUP -> AutoLogTime.REGEX;
        case LEVEL_GROUP -> LEVEL_REGEX;
        case LOGGER_GROUP -> LOGGER_REGEX;
        default -> MESSAGE_REGEX;
      };
    }

    private static DateTimeFormatter timeFormatter(final String timePattern)
        throws InvalidLogFormatException {
      if (timePattern.isBlank()) {
        throw new InvalidLogFormatException(LogFormatProblem.TIME_PATTERN_INVALID);
      }
      try {
        return DateTimeFormatter.ofPattern(timePattern, Locale.ROOT);
      } catch (final IllegalArgumentException e) {
        throw new InvalidLogFormatException(LogFormatProblem.TIME_PATTERN_INVALID, e.getMessage());
      }
    }

    private static String timeRegex(final String timePattern) {
      final StringBuilder timeRegex = new StringBuilder(NON_SPACE);
      boolean inSpace = false;
      for (int i = 0; i < timePattern.length(); i++) {
        final boolean space = Character.isWhitespace(timePattern.charAt(i));
        if (space && !inSpace) {
          timeRegex.append(WHITESPACE).append(NON_SPACE);
        }
        inSpace = space;
      }
      return timeRegex.toString();
    }

    private void flushLiteral() {
      if (!literal.isEmpty()) {
        regex.append(Pattern.quote(literal.toString()));
        literal.setLength(0);
      }
    }
  }
}
