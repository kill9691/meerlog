package io.monitor.collector;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

record AppLog(String app, Path file) {

  private static final Pattern CURRENT_LOG = Pattern.compile(".*\\.(log|json|jsonl)");
  private static final Pattern ROTATED_FILE =
      Pattern.compile(".*(\\d{4}-?\\d{2}-?\\d{2}.*|\\.\\d+)\\.(log|json|jsonl)");

  static List<AppLog> findAll(final Path logDir) throws IOException {
    final List<AppLog> found = new ArrayList<>();
    for (final Path appDir : list(logDir)) {
      if (Files.isDirectory(appDir)) {
        list(appDir).stream()
            .filter(AppLog::isCurrentLog)
            .map(file -> new AppLog(appDir.getFileName().toString(), file))
            .forEach(found::add);
      }
    }
    return found;
  }

  static Map<String, Boolean> findAppDirs(final Path logDir) throws IOException {
    final Map<String, Boolean> hasCurrentLogByApp = new LinkedHashMap<>();
    for (final Path appDir : list(logDir)) {
      if (Files.isDirectory(appDir)) {
        final boolean hasCurrentLog = list(appDir).stream().anyMatch(AppLog::isCurrentLog);
        hasCurrentLogByApp.put(appDir.getFileName().toString(), hasCurrentLog);
      }
    }
    return hasCurrentLogByApp;
  }

  private static boolean isCurrentLog(final Path file) {
    final String name = file.getFileName().toString();
    return CURRENT_LOG.matcher(name).matches() && !ROTATED_FILE.matcher(name).matches();
  }

  private static List<Path> list(final Path dir) throws IOException {
    try (Stream<Path> children = Files.list(dir)) {
      return children.sorted().toList();
    } catch (final UncheckedIOException e) {
      throw e.getCause();
    }
  }
}
