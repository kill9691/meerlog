package io.monitor.server.vo.collectors;

import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.entity.CollectorHeartbeatAppEntity;
import io.monitor.server.entity.CollectorHeartbeatEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public interface CollectorsStatusVo {

  Duration ONLINE_WINDOW = Duration.ofSeconds(90);

  interface Get {

    enum CollectorStatus {
      ONLINE,
      OFFLINE,
      NEVER
    }

    enum AppStatus {
      OK,
      DOWN,
      UNKNOWN
    }

    enum LogFormatStatus {
      AUTO,
      APPLIED,
      INVALID,
      NO_MATCH,
      OUTDATED
    }

    record Collector(
        long id,
        String name,
        CollectorStatus status,
        Instant lastHeartbeatAt,
        List<App> apps) {

      public static Collector from(
          final CollectorEntity collector,
          final List<CollectorHeartbeatEntity> heartbeats,
          final Instant now) {
        final List<CollectorHeartbeatEntity> newestFirst =
            heartbeats.stream()
                .sorted(
                    Comparator.comparing(CollectorHeartbeatEntity::getReceivedAt).reversed())
                .toList();
        final List<CollectorHeartbeatEntity> alive =
            newestFirst.stream().filter(heartbeat -> isAlive(heartbeat, now)).toList();
        final CollectorStatus status = statusOf(newestFirst, alive);
        final Map<String, List<CollectorHeartbeatAppEntity>> reports =
            reportsByApp(reportingHeartbeats(status, newestFirst, alive));
        final List<App> apps = new ArrayList<>();
        collector
            .getApps()
            .forEach(
                app ->
                    apps.add(
                        App.of(
                            app.getName(),
                            hasLogFormat(app),
                            reports.remove(app.getName()),
                            status)));
        reports.forEach(
            (name, appReports) -> apps.add(App.of(name, false, appReports, status)));
        return new Collector(
            collector.getId(),
            collector.getName(),
            status,
            newestFirst.stream()
                .findFirst()
                .map(CollectorHeartbeatEntity::getReceivedAt)
                .orElse(null),
            List.copyOf(apps));
      }

      private static boolean hasLogFormat(final CollectorAppEntity app) {
        return app.getLogFormat() != null;
      }

      private static boolean isAlive(final CollectorHeartbeatEntity heartbeat, final Instant now) {
        return !heartbeat.getReceivedAt().isBefore(now.minus(ONLINE_WINDOW));
      }

      private static CollectorStatus statusOf(
          final List<CollectorHeartbeatEntity> all, final List<CollectorHeartbeatEntity> alive) {
        if (all.isEmpty()) {
          return CollectorStatus.NEVER;
        }
        if (alive.isEmpty()) {
          return CollectorStatus.OFFLINE;
        }
        return CollectorStatus.ONLINE;
      }

      private static List<CollectorHeartbeatEntity> reportingHeartbeats(
          final CollectorStatus status,
          final List<CollectorHeartbeatEntity> all,
          final List<CollectorHeartbeatEntity> alive) {
        if (status == CollectorStatus.ONLINE) {
          return alive;
        }
        return all;
      }

      private static Map<String, List<CollectorHeartbeatAppEntity>> reportsByApp(
          final List<CollectorHeartbeatEntity> newestFirst) {
        final Map<String, List<CollectorHeartbeatAppEntity>> reports = new LinkedHashMap<>();
        newestFirst.forEach(heartbeat -> addReports(reports, heartbeat));
        return reports;
      }

      private static void addReports(
          final Map<String, List<CollectorHeartbeatAppEntity>> reports,
          final CollectorHeartbeatEntity heartbeat) {
        final Map<String, CollectorHeartbeatAppEntity> hostReports = new LinkedHashMap<>();
        heartbeat.getApps().forEach(app -> hostReports.putIfAbsent(app.getName(), app));
        hostReports.forEach(
            (name, app) -> reports.computeIfAbsent(name, key -> new ArrayList<>()).add(app));
      }
    }

    record App(
        String name,
        AppStatus status,
        CollectorHeartbeatAppEntity.LogStatus logStatus,
        CollectorHeartbeatAppEntity.Health health,
        Instant lastLogAt,
        LogFormatStatus logFormatStatus,
        List<String> formats) {

      private static App of(
          final String name,
          final boolean hasLogFormat,
          final List<CollectorHeartbeatAppEntity> newestFirst,
          final CollectorStatus collectorStatus) {
        if (newestFirst == null || newestFirst.isEmpty()) {
          return new App(name, AppStatus.UNKNOWN, null, null, null, null, List.of());
        }
        final Optional<CollectorHeartbeatAppEntity> healthy =
            newestFirst.stream().filter(App::isHealthy).findFirst();
        final CollectorHeartbeatAppEntity shown = healthy.orElse(newestFirst.getFirst());
        return new App(
            name,
            statusOf(healthy.isPresent(), collectorStatus),
            shown.getLogStatus(),
            shown.getHealth(),
            newestFirst.stream()
                .map(CollectorHeartbeatAppEntity::getLastLogAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null),
            logFormatStatusOf(shown, hasLogFormat),
            formatsOf(shown));
      }

      private static LogFormatStatus logFormatStatusOf(
          final CollectorHeartbeatAppEntity shown, final boolean hasLogFormat) {
        if (shown.getLogFormatStatus() != null) {
          return LogFormatStatus.valueOf(shown.getLogFormatStatus().name());
        }
        if (hasLogFormat) {
          return LogFormatStatus.OUTDATED;
        }
        return null;
      }

      private static List<String> formatsOf(final CollectorHeartbeatAppEntity shown) {
        if (shown.getFormats() == null) {
          return List.of();
        }
        return List.copyOf(shown.getFormats());
      }

      private static boolean isHealthy(final CollectorHeartbeatAppEntity report) {
        return report.getHealth() != CollectorHeartbeatAppEntity.Health.DOWN
            && report.getLogStatus() == CollectorHeartbeatAppEntity.LogStatus.OK;
      }

      private static AppStatus statusOf(
          final boolean anyHealthy, final CollectorStatus collectorStatus) {
        if (collectorStatus != CollectorStatus.ONLINE) {
          return AppStatus.UNKNOWN;
        }
        if (anyHealthy) {
          return AppStatus.OK;
        }
        return AppStatus.DOWN;
      }
    }
  }
}
