package io.monitor.collector;

import io.monitor.collector.Heartbeat.Health;
import io.monitor.collector.Heartbeat.LogFormatStatus;
import io.monitor.collector.Heartbeat.LogStatus;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class AppStatusTracker {

  private static final Logger log = LoggerFactory.getLogger(AppStatusTracker.class);

  private final AppLogFormats logFormats;
  private final Map<String, Instant> lastLogAtByApp = new ConcurrentHashMap<>();
  private final Set<AppLog> failingLogs = ConcurrentHashMap.newKeySet();
  private final Map<AppLog, String> formatByLog = new ConcurrentHashMap<>();
  private final Map<String, AtomicLong> startsByApp = new ConcurrentHashMap<>();
  private final Map<String, AtomicLong> droppedByApp = new ConcurrentHashMap<>();

  AppStatusTracker(final AppLogFormats logFormats) {
    this.logFormats = logFormats;
  }

  void linesRead(final String app) {
    lastLogAtByApp.put(app, Instant.now().truncatedTo(ChronoUnit.MILLIS));
  }

  void readFailed(final AppLog appLog) {
    failingLogs.add(appLog);
  }

  void readSucceeded(final AppLog appLog) {
    failingLogs.remove(appLog);
  }

  void parsed(final AppLog appLog, final String formatName, final LogParser.Counts counts) {
    if (formatName == null) {
      formatByLog.remove(appLog);
    } else {
      formatByLog.put(appLog, formatName);
    }
    add(startsByApp, appLog.app(), counts.starts());
    add(droppedByApp, appLog.app(), counts.dropped());
  }

  List<Heartbeat.App> report(final Path logDir, final Map<String, Health> healthByApp) {
    final Map<String, Boolean> hasCurrentLogByApp = findAppDirs(logDir);
    final List<Heartbeat.App> apps = new ArrayList<>();
    hasCurrentLogByApp.forEach(
        (app, hasCurrentLog) ->
            apps.add(appStatus(app, logStatus(app, hasCurrentLog), healthByApp)));
    healthByApp.keySet().stream()
        .filter(app -> !hasCurrentLogByApp.containsKey(app))
        .forEach(app -> apps.add(appStatus(app, LogStatus.NO_DIR, healthByApp)));
    return apps;
  }

  private Heartbeat.App appStatus(
      final String app, final LogStatus logStatus, final Map<String, Health> healthByApp) {
    return new Heartbeat.App(
        app,
        logStatus,
        lastLogAtByApp.get(app),
        healthByApp.get(app),
        logFormatStatus(app),
        formats(app));
  }

  private LogFormatStatus logFormatStatus(final String app) {
    final long starts = take(startsByApp, app);
    final long dropped = take(droppedByApp, app);
    final LogFormatStatus status = logFormats.status(app);
    if (status == LogFormatStatus.APPLIED && starts == 0 && dropped > 0) {
      return LogFormatStatus.NO_MATCH;
    }
    return status;
  }

  private List<String> formats(final String app) {
    return formatByLog.entrySet().stream()
        .filter(entry -> entry.getKey().app().equals(app))
        .map(Map.Entry::getValue)
        .distinct()
        .sorted()
        .toList();
  }

  private LogStatus logStatus(final String app, final boolean hasCurrentLog) {
    if (!hasCurrentLog) {
      return LogStatus.NO_FILE;
    }
    if (failingLogs.stream().anyMatch(appLog -> appLog.app().equals(app))) {
      return LogStatus.READ_ERROR;
    }
    return LogStatus.OK;
  }

  private static void add(final Map<String, AtomicLong> counts, final String app, final int n) {
    if (n > 0) {
      counts.computeIfAbsent(app, ignored -> new AtomicLong()).addAndGet(n);
    }
  }

  private static long take(final Map<String, AtomicLong> counts, final String app) {
    final AtomicLong count = counts.get(app);
    if (count == null) {
      return 0;
    }
    return count.getAndSet(0);
  }

  private static Map<String, Boolean> findAppDirs(final Path logDir) {
    try {
      return AppLog.findAppDirs(logDir);
    } catch (final IOException e) {
      log.debug("로그 폴더를 읽지 못해 앱 폴더가 없는 것으로 보냅니다: {}", e.toString());
      return Map.of();
    }
  }
}
