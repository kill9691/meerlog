package io.monitor.server.dto.collectors;

import io.monitor.server.dto.CollectorsDto;
import io.monitor.server.entity.CollectorHeartbeatAppEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public interface CollectorsHeartbeatDto {

  int MAX_APPS = 200;
  int MAX_HOST_LENGTH = 100;
  int MAX_FORMATS = 10;
  int MAX_FORMAT_LENGTH = 20;
  String NO_CONTROL_CHARS = "[^\\p{C}]+";
  String FORMAT_PATTERN = "[\\w.-]+";

  interface Post {

    record Req(
        @NotNull @Size(max = MAX_HOST_LENGTH) @Pattern(regexp = NO_CONTROL_CHARS)
            String host,
        @NotNull @Size(max = MAX_APPS) List<@NotNull @Valid App> apps) {}

    record App(
        @NotNull @Size(max = CollectorsDto.MAX_NAME_LENGTH) @Pattern(regexp = NO_CONTROL_CHARS)
            String name,
        @NotNull CollectorHeartbeatAppEntity.LogStatus logStatus,
        Instant lastLogAt,
        CollectorHeartbeatAppEntity.Health health,
        CollectorHeartbeatAppEntity.LogFormatStatus logFormatStatus,
        @Size(max = MAX_FORMATS)
            List<
                    @NotNull @Size(max = MAX_FORMAT_LENGTH) @Pattern(regexp = FORMAT_PATTERN)
                    String>
                formats) {}

    record Res(List<Res.App> apps) {

      public record App(String name, String logFormat) {}
    }
  }
}
