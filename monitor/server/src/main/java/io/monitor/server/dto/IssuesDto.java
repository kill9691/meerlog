package io.monitor.server.dto;

import java.time.Instant;

public interface IssuesDto {

  interface Get {

    record Req(String app, int limit, Instant createdFrom) {}
  }
}
