package io.monitor.server.notification;

import io.monitor.server.service.collectors.CollectorsStatusService;
import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationStatusWatcher {

  private final CollectorsStatusService collectorsStatusService;
  private final NotificationDispatcher notificationDispatcher;
  private final NotificationStatusTracker tracker = new NotificationStatusTracker();

  public NotificationStatusWatcher(
      final CollectorsStatusService collectorsStatusService,
      final NotificationDispatcher notificationDispatcher) {
    this.collectorsStatusService = collectorsStatusService;
    this.notificationDispatcher = notificationDispatcher;
  }

  @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.SECONDS)
  public void check() {
    tracker.update(collectorsStatusService.findAll()).forEach(notificationDispatcher::dispatch);
  }
}
