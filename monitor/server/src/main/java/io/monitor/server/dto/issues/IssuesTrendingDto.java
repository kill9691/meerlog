package io.monitor.server.dto.issues;

public interface IssuesTrendingDto {

  interface Get {

    record Req(int limit) {}
  }
}
