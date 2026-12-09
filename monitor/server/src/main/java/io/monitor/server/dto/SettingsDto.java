package io.monitor.server.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public interface SettingsDto {

  int MAX_RETENTION_DAYS = 3650;
  int MAX_PUBLIC_URL_LENGTH = 500;
  String PUBLIC_URL_PATTERN = "(https?://[^\\s\\p{C}]+)?";
  String TRAILING_SLASHES = "/+$";

  interface Get {

    record Res(int logRetentionDays, String publicUrl) {}
  }

  interface Put {

    record Req(
        @Min(1) @Max(MAX_RETENTION_DAYS) Integer logRetentionDays,
        @Size(max = MAX_PUBLIC_URL_LENGTH) @Pattern(regexp = PUBLIC_URL_PATTERN)
            String publicUrl) {

      public Req {
        if (publicUrl != null && !publicUrl.replaceAll(TRAILING_SLASHES, "").isEmpty()) {
          publicUrl = publicUrl.replaceAll(TRAILING_SLASHES, "");
        }
      }
    }
  }
}
