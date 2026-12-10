package io.monitor.server.grouping;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record PhpStack(String type, Optional<String> title, List<String> frames) {

  private static final int MAX_FRAMES = 5;
  private static final String ESCAPED_BACKSLASH = "\\\\";
  private static final String BACKSLASH = "\\";
  private static final String VENDOR = "/vendor/";
  private static final List<String> TRACE_HEADERS = List.of("[stacktrace]", "Stack trace:");

  private static final int MAX_FRAME_LINE_LENGTH = 1000;
  private static final int HEAD_WINDOW = 512;
  private static final int TAIL_WINDOW = 512;
  private static final String PHP_FILE = "(?<file>[^\\s()]*?\\.php)";

  private static final Pattern FRAME_START = Pattern.compile("^\\s*#\\d+ ");
  private static final Pattern FRAME =
      Pattern.compile(
          "^#\\d++ (?:(?<path>[^()]++)\\(\\d++\\)|\\[internal function\\]|\\{main\\}"
              + "|internal\\[call\\]:0)(?:: (?<function>[^()]++)\\(.*\\))?$");

  private static final List<ExceptionShape> EXCEPTION_SHAPES =
      List.of(
          new ExceptionShape(
              "[object] (",
              "\\[object\\] \\((?<type>[\\w\\\\]++)\\(code: [^)]*+\\): ",
              " at " + PHP_FILE + ":\\d++\\)",
              false),
          new ExceptionShape(
              "Uncaught ",
              "Uncaught (?<type>[\\w\\\\]++): ",
              " in " + PHP_FILE + ":\\d++",
              false),
          new ExceptionShape("", "(?<type>[\\w\\\\]++): ", " in " + PHP_FILE + ":\\d++$", true));

  static Optional<PhpStack> parse(final List<String> rawLines) {
    final List<String> lines = rawLines.stream().map(PhpStack::unescape).toList();
    final Optional<Thrown> exception = findException(lines);
    if (exception.isEmpty() && !hasTrace(lines)) {
      return Optional.empty();
    }
    final List<Frame> frames = frames(lines, exception.map(Thrown::file));
    return Optional.of(
        new PhpStack(
            exception.map(Thrown::type).orElse(""),
            exception.map(found -> found.type() + ": " + found.message()),
            mostRelevant(frames)));
  }

  private static String unescape(final String line) {
    return line.replace(ESCAPED_BACKSLASH, BACKSLASH);
  }

  private static boolean hasTrace(final List<String> lines) {
    final boolean hasFrames = lines.stream().anyMatch(line -> FRAME_START.matcher(line).find());
    final boolean hasTraceHeader =
        lines.stream().map(String::strip).anyMatch(TRACE_HEADERS::contains);
    return hasFrames && hasTraceHeader;
  }

  private static Optional<Thrown> findException(final List<String> lines) {
    return lines.stream().map(PhpStack::exceptionIn).flatMap(Optional::stream).findFirst();
  }

  private static Optional<Thrown> exceptionIn(final String line) {
    return EXCEPTION_SHAPES.stream()
        .map(shape -> shape.find(line))
        .flatMap(Optional::stream)
        .findFirst();
  }

  private static List<Frame> frames(final List<String> lines, final Optional<String> thrownIn) {
    final List<Matcher> trace =
        lines.stream()
            .map(String::strip)
            .filter(line -> line.length() <= MAX_FRAME_LINE_LENGTH)
            .map(FRAME::matcher)
            .filter(Matcher::matches)
            .toList();
    final List<Frame> frames = new ArrayList<>();
    thrownIn.ifPresent(file -> frames.add(new Frame(file, functionAt(trace, 0))));
    for (int i = 0; i < trace.size(); i++) {
      final String path = trace.get(i).group("path");
      if (path != null) {
        frames.add(new Frame(path, functionAt(trace, i + 1)));
      }
    }
    return frames;
  }

  private static String functionAt(final List<Matcher> trace, final int index) {
    if (index >= trace.size()) {
      return "";
    }
    return Optional.ofNullable(trace.get(index).group("function")).orElse("").strip();
  }

  private static List<String> mostRelevant(final List<Frame> innermostFirst) {
    final List<Frame> appFrames = innermostFirst.stream().filter(Frame::isAppCode).toList();
    if (appFrames.isEmpty()) {
      return innermostFirst.stream().limit(MAX_FRAMES).map(Frame::key).toList();
    }
    return appFrames.stream().limit(MAX_FRAMES).map(Frame::key).toList();
  }

  private record Thrown(String type, String message, String file) {}

  private record ExceptionShape(
      String marker, Pattern head, Pattern tail, boolean atLineStart) {

    private ExceptionShape(
        final String marker, final String head, final String tail, final boolean atLineStart) {
      this(marker, Pattern.compile(head), Pattern.compile(tail), atLineStart);
    }

    private Optional<Thrown> find(final String rawLine) {
      final String line = lineOf(rawLine);
      if (atLineStart) {
        return findFrom(line, 0);
      }
      int start = line.indexOf(marker);
      while (start >= 0) {
        final Optional<Thrown> found = findFrom(line, start);
        if (found.isPresent()) {
          return found;
        }
        start = line.indexOf(marker, start + 1);
      }
      return Optional.empty();
    }

    private String lineOf(final String rawLine) {
      if (atLineStart) {
        return rawLine.strip();
      }
      return rawLine;
    }

    private Optional<Thrown> findFrom(final String line, final int start) {
      final Matcher headMatcher =
          head.matcher(line).region(start, Math.min(line.length(), start + HEAD_WINDOW));
      if (!headMatcher.lookingAt()) {
        return Optional.empty();
      }
      final int messageStart = headMatcher.end();
      final Matcher tailMatcher =
          tail.matcher(line)
              .region(Math.max(messageStart, line.length() - TAIL_WINDOW), line.length());
      int fileAt = -1;
      String file = null;
      while (tailMatcher.find()) {
        fileAt = tailMatcher.start();
        file = tailMatcher.group("file");
      }
      if (file == null) {
        return Optional.empty();
      }
      return Optional.of(
          new Thrown(headMatcher.group("type"), line.substring(messageStart, fileAt), file));
    }
  }

  private record Frame(String path, String function) {

    private boolean isAppCode() {
      return !normalizedPath().contains(VENDOR);
    }

    private String normalizedPath() {
      return path.strip().replace('\\', '/');
    }

    private String key() {
      return FramePaths.lastSegments(normalizedPath()) + ":" + function;
    }
  }
}
