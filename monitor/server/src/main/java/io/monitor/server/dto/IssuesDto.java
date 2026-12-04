package io.monitor.server.dto;

public interface IssuesDto {

  interface Get {

    record Req(String app, int limit) {}
  }
}
