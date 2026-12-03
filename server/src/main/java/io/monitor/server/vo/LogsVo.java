package io.monitor.server.vo;

import java.time.Instant;

public interface LogsVo {

  interface Get {

    record Log(
        long id,
        Instant loggedAt,
        String host,
        String app,
        String level,
        String logger,
        String message,
        Long issueId) {}
  }
}
