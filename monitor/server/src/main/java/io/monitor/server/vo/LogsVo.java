package io.monitor.server.vo;

import io.monitor.server.entity.LogEntity;
import java.time.Instant;

public interface LogsVo {

  interface Get {

    interface Counts {

      record Count(String app, String level, long slot, long count) {}
    }

    record Log(
        long id,
        Instant loggedAt,
        String host,
        String app,
        String level,
        String logger,
        String message,
        Long issueId) {

      public static Log from(final LogEntity entity) {
        return new Log(
            entity.getId(),
            entity.getLoggedAt(),
            entity.getHost(),
            entity.getApp(),
            entity.getLevel(),
            entity.getLogger(),
            entity.getMessage(),
            entity.getIssueId());
      }
    }
  }
}
