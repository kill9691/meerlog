package io.monitor.server.vo.collectors.logformat;

import io.monitor.server.logformat.ParsedLogLine;
import java.time.Instant;

public interface CollectorsLogFormatTestVo {

  interface Post {

    record Line(boolean start, Instant time, String level, String logger, String message) {

      public static Line from(final ParsedLogLine parsed) {
        return new Line(true, parsed.time(), parsed.level(), parsed.logger(), parsed.message());
      }

      public static Line continuation() {
        return new Line(false, null, null, null, null);
      }
    }
  }
}
