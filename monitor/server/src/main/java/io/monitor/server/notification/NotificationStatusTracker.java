package io.monitor.server.notification;

import io.monitor.server.entity.CollectorHeartbeatAppEntity;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.App;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.AppStatus;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.Collector;
import io.monitor.server.vo.collectors.CollectorsStatusVo.Get.CollectorStatus;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class NotificationStatusTracker {

  private final Set<Long> offlineSinceStart = new HashSet<>();
  private Map<Long, Collector> previous;

  public synchronized List<NotificationEvent> update(final List<Collector> current) {
    final Map<Long, Collector> byId = byId(current);
    final List<NotificationEvent> events = new ArrayList<>();
    if (previous == null) {
      current.stream()
          .filter(collector -> collector.status() == CollectorStatus.OFFLINE)
          .forEach(collector -> offlineSinceStart.add(collector.id()));
    } else {
      current.forEach(collector -> addChanges(events, collector));
    }
    offlineSinceStart.retainAll(byId.keySet());
    previous = byId;
    return List.copyOf(events);
  }

  private void addChanges(final List<NotificationEvent> events, final Collector collector) {
    final Collector before = previous.get(collector.id());
    final boolean backFromStart =
        collector.status() == CollectorStatus.ONLINE && offlineSinceStart.remove(collector.id());
    if (before == null) {
      return;
    }
    if (!backFromStart) {
      addCollectorChange(events, before, collector);
    }
    addAppChanges(events, before, collector);
  }

  private static Map<Long, Collector> byId(final List<Collector> collectors) {
    return collectors.stream()
        .collect(Collectors.toMap(Collector::id, Function.identity(), (first, second) -> first));
  }

  private static void addCollectorChange(
      final List<NotificationEvent> events, final Collector before, final Collector now) {
    if (before.status() == CollectorStatus.ONLINE && now.status() == CollectorStatus.OFFLINE) {
      events.add(
          new NotificationEvent.Collector(false, now.id(), now.name(), now.lastHeartbeatAt()));
    }
    if (before.status() == CollectorStatus.OFFLINE && now.status() == CollectorStatus.ONLINE) {
      events.add(
          new NotificationEvent.Collector(true, now.id(), now.name(), now.lastHeartbeatAt()));
    }
  }

  private static void addAppChanges(
      final List<NotificationEvent> events, final Collector before, final Collector now) {
    final Map<String, AppStatus> beforeStatus =
        before.apps().stream()
            .collect(Collectors.toMap(App::name, App::status, (first, second) -> first));
    now.apps()
        .forEach(
            app -> {
              final AppStatus was = beforeStatus.get(app.name());
              if (was == AppStatus.OK && app.status() == AppStatus.DOWN) {
                events.add(
                    new NotificationEvent.App(
                        false, now.id(), now.name(), app.name(), reasonOf(app)));
              }
              if (was == AppStatus.DOWN && app.status() == AppStatus.OK) {
                events.add(
                    new NotificationEvent.App(true, now.id(), now.name(), app.name(), null));
              }
            });
  }

  private static NotificationEvent.DownReason reasonOf(final App app) {
    if (app.health() == CollectorHeartbeatAppEntity.Health.DOWN || app.logStatus() == null) {
      return NotificationEvent.DownReason.HEALTH_CHECK_FAILED;
    }
    return switch (app.logStatus()) {
      case NO_DIR -> NotificationEvent.DownReason.LOG_FOLDER_MISSING;
      case NO_FILE -> NotificationEvent.DownReason.NO_LOG_FILE;
      case READ_ERROR -> NotificationEvent.DownReason.READ_ERROR;
      case OK -> NotificationEvent.DownReason.HEALTH_CHECK_FAILED;
    };
  }
}
