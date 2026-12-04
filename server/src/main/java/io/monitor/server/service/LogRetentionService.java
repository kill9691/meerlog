package io.monitor.server.service;

import io.monitor.server.repository.LogRepository;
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

  private final SettingsService settingsService;
  private final LogRepository logRepository;

  public LogRetentionService(
      final SettingsService settingsService, final LogRepository logRepository) {
    this.settingsService = settingsService;
    this.logRepository = logRepository;
  }

  @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
  public void dropExpiredPartitions() {
    final LocalDate oldestKept =
        LocalDate.now(ZoneOffset.UTC).minusDays(settingsService.find().logRetentionDays());
    logRepository.dropPartitionsBefore(oldestKept);
    log.info("보관 기간이 지난 로그를 정리했습니다: {} 이전", oldestKept);
  }
}
