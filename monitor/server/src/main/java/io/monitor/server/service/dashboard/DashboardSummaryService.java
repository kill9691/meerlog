package io.monitor.server.service.dashboard;

import io.monitor.server.dto.dashboard.DashboardSummaryDto;
import io.monitor.server.repository.IssueQueryRepository;
import io.monitor.server.repository.LogCountQueryRepository;
import io.monitor.server.service.LogCountService;
import io.monitor.server.service.TimeBuckets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DashboardSummaryService {

  private static final String ERROR_LEVEL = "ERROR";
  private static final Duration ERROR_PERIOD = Duration.ofHours(1);
  private static final Duration MAX_SINCE_AGE = Duration.ofHours(48);

  private final LogCountQueryRepository logCountQueryRepository;
  private final IssueQueryRepository issueQueryRepository;
  private final Clock clock;

  public DashboardSummaryService(
      final LogCountQueryRepository logCountQueryRepository,
      final IssueQueryRepository issueQueryRepository,
      final Clock clock) {
    this.logCountQueryRepository = logCountQueryRepository;
    this.issueQueryRepository = issueQueryRepository;
    this.clock = clock;
  }

  public DashboardSummaryDto.Get.Res find(final DashboardSummaryDto.Get.Req req) {
    final Instant now = clock.instant();
    if (!isAllowedSince(req.since(), now)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    final Instant errorFrom = errorFrom(now);
    final Instant previousFrom = errorFrom.minus(ERROR_PERIOD);
    return new DashboardSummaryDto.Get.Res(
        logCountQueryRepository.sumCount(ERROR_LEVEL, errorFrom, errorFrom.plus(ERROR_PERIOD)),
        logCountQueryRepository.sumCount(ERROR_LEVEL, previousFrom, errorFrom),
        errorFrom,
        issueQueryRepository.countCreatedSince(req.since()));
  }

  static Instant errorFrom(final Instant now) {
    return TimeBuckets.floor(now, LogCountService.MINUTE)
        .minus(ERROR_PERIOD)
        .plus(LogCountService.MINUTE);
  }

  static boolean isAllowedSince(final Instant since, final Instant now) {
    return !since.isBefore(now.minus(MAX_SINCE_AGE)) && !since.isAfter(now);
  }
}
