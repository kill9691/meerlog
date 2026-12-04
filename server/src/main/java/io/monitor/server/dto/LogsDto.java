package io.monitor.server.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface LogsDto {

  interface Get {

    record Req(
        String app,
        String host,
        String level,
        String keyword,
        Long issueId,
        int hours,
        Instant from,
        Instant to,
        Instant before,
        Long beforeId,
        int limit) {}

    interface Counts {

      record Req(int seconds, Instant to) {}

      record Res(
          int slotSeconds,
          long firstSlot,
          long lastSlot,
          Map<String, Map<String, long[]>> countsByAppAndLevel) {}
    }
  }

  interface Post {

    record Req(@NotNull String host, @NotNull String app, @NotNull List<@NotNull @Valid Log> logs) {

      public Req withoutNul() {
        return new Req(
            removeNul(host), removeNul(app), logs.stream().map(Log::withoutNul).toList());
      }
    }

    record Log(
        @NotNull Instant time,
        @NotNull String level,
        @NotNull String logger,
        @NotNull String message) {

      private Log withoutNul() {
        return new Log(time, removeNul(level), removeNul(logger), removeNul(message));
      }
    }

    private static String removeNul(final String text) {
      return text.replace("\0", "");
    }
  }
}
