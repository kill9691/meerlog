package io.monitor.server.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public interface LogsDto {

  interface Get {

    record Req(String app, String host, String level, int hours, int limit) {}
  }

  interface Post {

    record Req(
        @NotNull String host, @NotNull String app, @NotNull List<@NotNull @Valid Log> logs) {}

    record Log(
        @NotNull Instant time,
        @NotNull String level,
        @NotNull String logger,
        @NotNull String message) {}
  }
}
