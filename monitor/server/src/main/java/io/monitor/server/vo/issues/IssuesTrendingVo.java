package io.monitor.server.vo.issues;

import io.monitor.server.entity.IssueEntity;
import java.time.Instant;
import java.util.List;

public interface IssuesTrendingVo {

  interface Get {

    enum Kind {
      SURGING,
      REOPENED,
      NEW
    }

    record Count(long issueId, long recentCount, long previousCount) {}

    record Issue(
        long id,
        String app,
        String title,
        String location,
        long eventCount,
        Instant firstSeen,
        Instant lastSeen,
        List<String> hosts,
        List<Kind> kinds,
        long recentCount,
        double hourlyAverage,
        Instant createdAt,
        Instant reopenedAt) {

      public static Issue from(
          final IssueEntity entity,
          final List<Kind> kinds,
          final long recentCount,
          final double hourlyAverage) {
        return new Issue(
            entity.getId(),
            entity.getApp(),
            entity.getTitle(),
            entity.getLocation(),
            entity.getEventCount(),
            entity.getFirstSeen(),
            entity.getLastSeen(),
            List.of(entity.getHosts()),
            kinds,
            recentCount,
            hourlyAverage,
            entity.getCreatedAt(),
            entity.getReopenedAt());
      }
    }
  }
}
