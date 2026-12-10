package io.monitor.server.grouping;

import java.util.List;
import java.util.regex.Pattern;

final class FramePaths {

  private static final int PATH_SEGMENTS = 2;
  private static final Pattern PATH_SEPARATOR = Pattern.compile("[/\\\\]+");

  private FramePaths() {}

  static String lastSegments(final String path) {
    final List<String> segments =
        PATH_SEPARATOR.splitAsStream(path).filter(segment -> !segment.isEmpty()).toList();
    final List<String> tail =
        segments.subList(Math.max(0, segments.size() - PATH_SEGMENTS), segments.size());
    return String.join("/", tail);
  }
}
