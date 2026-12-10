package io.monitor.server.dto.collectors.logformat;

import io.monitor.server.logformat.LogFormatProblem;
import io.monitor.server.vo.collectors.logformat.CollectorsLogFormatTestVo;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.ZoneId;
import java.util.List;

public interface CollectorsLogFormatTestDto {

  int MAX_LINES = 20;
  int MAX_LINE_LENGTH = 2000;

  interface Post {

    record Req(
        @NotNull String logFormat,
        String timeZone,
        @NotNull @Size(min = 1, max = MAX_LINES)
            List<@NotNull @Size(max = MAX_LINE_LENGTH) String> lines) {

      @AssertTrue
      public boolean isTimeZoneSupported() {
        return timeZone == null || ZoneId.getAvailableZoneIds().contains(timeZone);
      }
    }

    record Res(
        boolean valid,
        LogFormatProblem problem,
        String problemDetail,
        boolean timedOut,
        List<CollectorsLogFormatTestVo.Post.Line> results) {

      public static Res invalid(final LogFormatProblem problem, final String problemDetail) {
        return new Res(false, problem, problemDetail, false, List.of());
      }

      public static Res valid(
          final boolean timedOut, final List<CollectorsLogFormatTestVo.Post.Line> results) {
        return new Res(true, null, null, timedOut, List.copyOf(results));
      }
    }
  }
}
