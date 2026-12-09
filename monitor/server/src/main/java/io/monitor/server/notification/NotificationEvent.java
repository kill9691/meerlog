package io.monitor.server.notification;

import io.monitor.server.entity.NotificationChannelEntity;
import java.time.Instant;

public sealed interface NotificationEvent {

  default boolean isSubscribedBy(final NotificationChannelEntity channel) {
    return switch (this) {
      case Issue issue when issue.reopened() -> channel.isReopenedIssue();
      case Issue issue -> channel.isNewIssue();
      case Collector collector -> channel.isCollector();
      case App app -> channel.isApp();
    };
  }

  record Issue(
      boolean reopened, long issueId, String app, String title, String location, String host)
      implements NotificationEvent {}

  record Collector(boolean online, long collectorId, String collectorName, Instant lastHeartbeatAt)
      implements NotificationEvent {}

  record App(
      boolean ok, long collectorId, String collectorName, String app, DownReason reason)
      implements NotificationEvent {}

  enum DownReason {
    HEALTH_CHECK_FAILED,
    LOG_FOLDER_MISSING,
    NO_LOG_FILE,
    READ_ERROR
  }
}
