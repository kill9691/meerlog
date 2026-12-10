package io.monitor.server.grouping;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record NodeStack(String type, Optional<String> exceptionLine, List<String> frames) {

  private static final int MAX_FRAMES = 5;
  private static final String FILE_SCHEME = "file://";
  private static final String EVAL_PREFIX = "eval at ";

  private static final int MAX_FRAME_LINE_LENGTH = 1000;
  private static final Pattern WRAPPED_NODE_FRAME =
      Pattern.compile("^\\s*+at [^()]*+\\([^()]+:\\d+:\\d++\\)$");
  private static final Pattern BARE_NODE_FRAME =
      Pattern.compile("^\\s*+at (?<location>[^\\s()]+):\\d+:\\d++$");
  private static final List<String> PATH_MARKERS = List.of("/", "\\", "file:");
  private static final Pattern FRAME =
      Pattern.compile(
          "^\\s*at (?:async )?(?:new )?(?:(?<function>.+?) \\()?(?<location>.+?)"
              + "(?::\\d+:\\d+)?\\)?$");
  private static final Pattern EXCEPTION_LINE =
      Pattern.compile("^(?<type>[A-Za-z_$][\\w$]*(?: \\[[A-Z0-9_]+\\])?)(?:: .*)?$");
  private static final Pattern FUNCTION_PREFIX = Pattern.compile("^(?:async |new )+");
  private static final Pattern FUNCTION_ALIAS = Pattern.compile(" \\[as [^\\]]+\\]");
  private static final Pattern EVAL_LOCATION =
      Pattern.compile("^eval at [^(]*\\((?<location>[^),]+?)(?::\\d+:\\d+)?[),]");
  private static final Pattern ARRAY_INDEX = Pattern.compile("^index \\d+$");
  private static final Pattern ABSOLUTE_PATH = Pattern.compile("^(?:/|[A-Za-z]:/)");

  private static final Pattern WINDOWS_DRIVE_SLASH = Pattern.compile("^/(?=[A-Za-z]:)");

  private static final List<String> ANONYMOUS_FUNCTIONS =
      List.of("Object.<anonymous>", "<anonymous>");
  private static final List<String> LIBRARY_PREFIXES = List.of("node:", "internal/");
  private static final List<String> LIBRARY_LOCATIONS = List.of("<anonymous>", "native");
  private static final String NODE_MODULES = "node_modules/";

  static Optional<NodeStack> parse(final List<String> lines) {
    final int firstFrame = firstNodeFrame(lines);
    if (firstFrame < 0) {
      return Optional.empty();
    }
    final List<Frame> frames =
        lines.subList(firstFrame, lines.size()).stream()
            .filter(line -> line.length() <= MAX_FRAME_LINE_LENGTH)
            .map(FRAME::matcher)
            .filter(Matcher::matches)
            .map(NodeStack::toFrame)
            .toList();
    final Optional<Matcher> exception = findException(lines, firstFrame);
    return Optional.of(
        new NodeStack(
            exception.map(line -> line.group("type")).orElse(""),
            exception.map(Matcher::group),
            mostRelevant(frames)));
  }

  private static int firstNodeFrame(final List<String> lines) {
    for (int i = 0; i < lines.size(); i++) {
      if (isNodeFrame(lines.get(i))) {
        return firstFrameAtOrBefore(lines, i);
      }
    }
    return -1;
  }

  private static boolean isNodeFrame(final String line) {
    if (line.length() > MAX_FRAME_LINE_LENGTH) {
      return false;
    }
    if (WRAPPED_NODE_FRAME.matcher(line).matches()) {
      return true;
    }
    final Matcher bare = BARE_NODE_FRAME.matcher(line);
    return bare.matches() && PATH_MARKERS.stream().anyMatch(bare.group("location")::contains);
  }

  private static boolean isFrame(final String line) {
    return line.length() <= MAX_FRAME_LINE_LENGTH && FRAME.matcher(line).matches();
  }

  private static int firstFrameAtOrBefore(final List<String> lines, final int nodeFrame) {
    int first = nodeFrame;
    while (first > 0 && isFrame(lines.get(first - 1))) {
      first--;
    }
    return first;
  }

  private static Optional<Matcher> findException(final List<String> lines, final int firstFrame) {
    for (int i = firstFrame - 1; i >= 0; i--) {
      final Matcher matcher = EXCEPTION_LINE.matcher(lines.get(i).strip());
      if (matcher.matches()) {
        return Optional.of(matcher);
      }
    }
    return Optional.empty();
  }

  private static Frame toFrame(final Matcher frame) {
    return new Frame(
        normalizeFunction(Optional.ofNullable(frame.group("function")).orElse("")),
        normalizeLocation(frame.group("location")));
  }

  private static String normalizeFunction(final String function) {
    final String withoutPrefix = FUNCTION_PREFIX.matcher(function.strip()).replaceFirst("");
    final String withoutAlias = FUNCTION_ALIAS.matcher(withoutPrefix).replaceAll("");
    if (ANONYMOUS_FUNCTIONS.contains(withoutAlias)) {
      return "";
    }
    return withoutAlias;
  }

  private static String normalizeLocation(final String location) {
    final String callSite = evalCallSite(location.strip());
    final String withoutScheme = removeFileScheme(callSite);
    return withoutScheme.replace('\\', '/');
  }

  private static String evalCallSite(final String location) {
    if (!location.startsWith(EVAL_PREFIX)) {
      return location;
    }
    final Matcher matcher = EVAL_LOCATION.matcher(location);
    if (matcher.find()) {
      return matcher.group("location");
    }
    return location;
  }

  private static String removeFileScheme(final String location) {
    if (!location.startsWith(FILE_SCHEME)) {
      return location;
    }
    final String path = location.substring(FILE_SCHEME.length());
    return WINDOWS_DRIVE_SLASH.matcher(path).replaceFirst("");
  }

  private static List<String> mostRelevant(final List<Frame> innermostFirst) {
    final List<Frame> appFrames = innermostFirst.stream().filter(Frame::isAppCode).toList();
    if (appFrames.isEmpty()) {
      return innermostFirst.stream().limit(MAX_FRAMES).map(Frame::key).toList();
    }
    return appFrames.stream().limit(MAX_FRAMES).map(Frame::key).toList();
  }

  private record Frame(String function, String location) {

    private boolean isAppCode() {
      return !location.contains(NODE_MODULES)
          && LIBRARY_PREFIXES.stream().noneMatch(location::startsWith)
          && !LIBRARY_LOCATIONS.contains(location)
          && !ARRAY_INDEX.matcher(location).matches()
          && ABSOLUTE_PATH.matcher(location).find();
    }

    private String key() {
      return FramePaths.lastSegments(location) + ":" + function;
    }
  }
}
