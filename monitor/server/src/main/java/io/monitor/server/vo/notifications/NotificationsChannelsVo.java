package io.monitor.server.vo.notifications;

import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.entity.NotificationChannelEntity.Type;
import java.net.URI;
import java.util.Optional;

public interface NotificationsChannelsVo {

  interface Get {

    record Channel(
        long id,
        Type type,
        String name,
        String target,
        String language,
        boolean enabled,
        Events events) {

      private static final String HIDDEN_PATH = "/…/";
      private static final String CHAT_PREFIX = "chat ";
      private static final int SHOWN_SUFFIX_LENGTH = 4;

      public static Channel from(final NotificationChannelEntity entity) {
        return new Channel(
            entity.getId(),
            entity.getType(),
            entity.getName(),
            target(entity),
            entity.getLanguage(),
            entity.isEnabled(),
            new Events(
                entity.isNewIssue(),
                entity.isReopenedIssue(),
                entity.isCollector(),
                entity.isApp()));
      }

      private static String target(final NotificationChannelEntity entity) {
        if (entity.getType() == Type.TELEGRAM) {
          return CHAT_PREFIX + entity.getChatId();
        }
        return hostOf(entity.getUrl()) + HIDDEN_PATH + suffixOf(entity.getUrl());
      }

      private static String hostOf(final String url) {
        try {
          return Optional.ofNullable(URI.create(url).getHost()).orElse("");
        } catch (final IllegalArgumentException e) {
          return "";
        }
      }

      private static String suffixOf(final String url) {
        return url.substring(Math.max(0, url.length() - SHOWN_SUFFIX_LENGTH));
      }
    }

    record Events(boolean newIssue, boolean reopenedIssue, boolean collector, boolean app) {}
  }
}
