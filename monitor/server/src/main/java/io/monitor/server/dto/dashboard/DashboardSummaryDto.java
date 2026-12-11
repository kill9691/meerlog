package io.monitor.server.dto.dashboard;

import java.time.Instant;

public interface DashboardSummaryDto {

  interface Get {

    record Req(Instant since) {}

    record Res(long errorCount, long previousErrorCount, Instant errorFrom, long newIssueCount) {}
  }
}
