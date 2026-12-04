package io.monitor.server.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public interface SettingsDto {

  int MAX_RETENTION_DAYS = 3650;

  interface Get {

    record Res(int logRetentionDays) {}
  }

  interface Put {

    record Req(@NotNull @Min(1) @Max(MAX_RETENTION_DAYS) Integer logRetentionDays) {}
  }
}
