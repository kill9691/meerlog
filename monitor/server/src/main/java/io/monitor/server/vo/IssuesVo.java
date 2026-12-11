package io.monitor.server.vo;

import io.monitor.server.entity.IssueEntity;
import java.time.Instant;
import java.util.List;

public interface IssuesVo {

  interface Get {

    record Issue(
        long id,
        String app,
        String title,
        String location,
        long eventCount,
        Instant firstSeen,
        Instant lastSeen,
        List<String> hosts,
        Instant createdAt,
        Instant reopenedAt) {

      public static Issue from(final IssueEntity entity) {
        return new Issue(
            entity.getId(),
            entity.getApp(),
            entity.getTitle(),
            entity.getLocation(),
            entity.getEventCount(),
            entity.getFirstSeen(),
            entity.getLastSeen(),
            List.of(entity.getHosts()),
            entity.getCreatedAt(),
            entity.getReopenedAt());
      }
    }
  }
}
