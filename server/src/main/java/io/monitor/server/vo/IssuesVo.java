package io.monitor.server.vo;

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
        List<String> hosts) {}
  }
}
