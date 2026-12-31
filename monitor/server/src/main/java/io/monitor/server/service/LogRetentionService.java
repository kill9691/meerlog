package io.monitor.server.service;

import io.monitor.server.repository.AnalysisQueryRepository;
import io.monitor.server.repository.IssueCountQueryRepository;
import io.monitor.server.repository.LogCountQueryRepository;
import io.monitor.server.repository.LogRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class LogRetentionService {

  private static final Logger log = LoggerFactory.getLogger(LogRetentionService.class);
  private static final Duration ISSUE_COUNT_RETENTION = Duration.ofHours(48);

  private final SettingsService settingsService;
  private final LogRepository logRepository;
  private final LogCountQueryRepository logCountQueryRepository;
  private final IssueCountQueryRepository issueCountQueryRepository;
  private final AnalysisQueryRepository analysisQueryRepository;
  private final Clock clock;

  public LogRetentionService(
      final SettingsService settingsService,
      final LogRepository logRepository,
      final LogCountQueryRepository logCountQueryRepository,
      final IssueCountQueryRepository issueCountQueryRepository,
      final AnalysisQueryRepository analysisQueryRepository,
      final Clock clock) {
    this.settingsService = settingsService;
    this.logRepository = logRepository;
    this.logCountQueryRepository = logCountQueryRepository;
    this.issueCountQueryRepository = issueCountQueryRepository;
    this.analysisQueryRepository = analysisQueryRepository;
    this.clock = clock;
  }

  @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
  public void dropExpiredPartitions() {
    final LocalDate oldestKept =
        LocalDate.now(ZoneOffset.UTC).minusDays(settingsService.find().logRetentionDays());
    logRepository.dropPartitionsBefore(oldestKept);
    log.info("보관 기간이 지난 로그를 정리했습니다: {} 이전", oldestKept);
    final long logCounts =
        logCountQueryRepository.deleteBefore(oldestKept.atStartOfDay(ZoneOffset.UTC).toInstant());
    final Instant issueCountsKept = clock.instant().minus(ISSUE_COUNT_RETENTION);
    final long issueCounts = issueCountQueryRepository.deleteBefore(issueCountsKept);
    log.info(
        "보관 기간이 지난 건수를 정리했습니다: 로그 건수 {}행, 이슈 건수 {}행 ({} 이전)",
        logCounts,
        issueCounts,
        issueCountsKept);
    // 분석 결과에는 로그 내용이 인용되므로 로그와 함께 지운다
    final long analyses =
        analysisQueryRepository.deleteBefore(oldestKept.atStartOfDay(ZoneOffset.UTC).toInstant());
    log.info("보관 기간이 지난 분석을 정리했습니다: {}건", analyses);
  }
}
