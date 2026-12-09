package io.monitor.server.grouping;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record PythonTraceback(String type, Optional<String> exceptionLine, List<String> frames) {

  private static final String TRACEBACK_HEADER = "Traceback (most recent call last):";
  private static final int MAX_FRAMES = 5;
  private static final int PATH_SEGMENTS = 2;

  private static final Pattern FRAME =
      Pattern.compile("^\\s*File \"(?<path>[^\"]+)\", line \\d+(?:, in (?<function>.+))?$");
  private static final Pattern EXCEPTION_LINE =
      Pattern.compile("^(?<type>[A-Za-z_][\\w.]*)(?::.*)?$");
  private static final Pattern PATH_SEPARATOR = Pattern.compile("[/\\\\]+");

  private static final List<String> LIBRARY_PATHS =
      List.of("site-packages/", "dist-packages/", "/lib/python3", "<frozen ", "/Lib/");

  static Optional<PythonTraceback> parse(final List<String> lines) {
    final int header = lastTracebackHeader(lines);
    if (header < 0) {
      return Optional.empty();
    }
    final List<String> block = lines.subList(header + 1, lines.size());
    final List<String> rawFrames =
        block.stream()
            .map(FRAME::matcher)
            .filter(Matcher::matches)
            .map(PythonTraceback::normalize)
            .toList()
            .reversed();
    final Optional<Matcher> exception = findException(block);
    return Optional.of(
        new PythonTraceback(
            exception.map(line -> line.group("type")).orElse(""),
            exception.map(Matcher::group),
            mostRelevant(rawFrames)));
  }

  private static int lastTracebackHeader(final List<String> lines) {
    for (int i = lines.size() - 1; i >= 0; i--) {
      if (lines.get(i).strip().equals(TRACEBACK_HEADER)) {
        return i;
      }
    }
    return -1;
  }

  private static Optional<Matcher> findException(final List<String> block) {
    return block.stream()
        .filter(line -> !line.isBlank())
        .filter(line -> !Character.isWhitespace(line.charAt(0)))
        .findFirst()
        .map(EXCEPTION_LINE::matcher)
        .filter(Matcher::matches);
  }

  private static List<String> mostRelevant(final List<String> innermostFirst) {
    final List<String> appFrames =
        innermostFirst.stream().filter(PythonTraceback::isAppCode).toList();
    if (appFrames.isEmpty()) {
      return innermostFirst.stream().limit(MAX_FRAMES).map(PythonTraceback::shortPath).toList();
    }
    return appFrames.stream().limit(MAX_FRAMES).map(PythonTraceback::shortPath).toList();
  }

  private static String normalize(final Matcher frame) {
    final String path = frame.group("path").replace('\\', '/');
    final String function = Optional.ofNullable(frame.group("function")).orElse("").strip();
    return path + ":" + function;
  }

  private static boolean isAppCode(final String frame) {
    return LIBRARY_PATHS.stream().noneMatch(frame::contains);
  }

  private static String shortPath(final String frame) {
    final int separator = frame.lastIndexOf(':');
    final List<String> segments =
        PATH_SEPARATOR.splitAsStream(frame.substring(0, separator))
            .filter(segment -> !segment.isEmpty())
            .toList();
    final List<String> tail =
        segments.subList(Math.max(0, segments.size() - PATH_SEGMENTS), segments.size());
    return String.join("/", tail) + frame.substring(separator);
  }
}
