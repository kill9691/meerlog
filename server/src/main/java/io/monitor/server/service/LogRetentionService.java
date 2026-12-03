package io.monitor.server.service;

import io.monitor.server.LogRetentionProperties;
import io.monitor.server.repository.LogPartitionRepository;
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

  private final LogRetentionProperties logRetentionProperties;
  private final LogPartitionRepository logPartitionRepository;

  public LogRetentionService(
      final LogRetentionProperties logRetentionProperties,
      final LogPartitionRepository logPartitionRepository) {
    this.logRetentionProperties = logRetentionProperties;
    this.logPartitionRepository = logPartitionRepository;
  }

  @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
  public void dropExpiredPartitions() {
    final LocalDate oldestKept =
        LocalDate.now(ZoneOffset.UTC).minusDays(logRetentionProperties.days());
    for (final LocalDate date : logPartitionRepository.findDates()) {
      if (date.isBefore(oldestKept)) {
        logPartitionRepository.drop(date);
        log.info("보관 기간이 지난 로그를 지웠습니다: {}", date);
      }
    }
  }
}
