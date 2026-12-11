package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.entity.LogEntity;
import io.monitor.server.repository.LogCountQueryRepository;
import io.monitor.server.repository.LogQueryRepository;
import io.monitor.server.repository.LogRepository;
import io.monitor.server.vo.LogsVo;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LogsService {

  private static final List<Integer> SLOT_SECONDS = List.of(1, 5, 10, 60, 300, 900, 3600);
  private static final int MAX_SLOTS = 360;
  private static final int MINUTE_SECONDS = 60;
  private static final int HOUR_SECONDS = 3600;
  private static final int COLLECT_DELAY_SECONDS = 3;
  private static final Duration RECENT_APPS_PERIOD = Duration.ofDays(1);

  private final LogRepository logRepository;
  private final LogQueryRepository logQueryRepository;
  private final LogCountQueryRepository logCountQueryRepository;
  private final LogCountService logCountService;
  private final IssuesService issuesService;
  private final TransactionTemplate transactionTemplate;

  public LogsService(
      final LogRepository logRepository,
      final LogQueryRepository logQueryRepository,
      final LogCountQueryRepository logCountQueryRepository,
      final LogCountService logCountService,
      final IssuesService issuesService,
      final TransactionTemplate transactionTemplate) {
    this.logRepository = logRepository;
    this.logQueryRepository = logQueryRepository;
    this.logCountQueryRepository = logCountQueryRepository;
    this.logCountService = logCountService;
    this.issuesService = issuesService;
    this.transactionTemplate = transactionTemplate;
  }

  enum CountSource {
    LOG,
    MINUTE,
    HOUR
  }

  public void save(final LogsDto.Post.Req req) {
    final LogsDto.Post.Req storable = req.toStorable();
    storable.logs().stream()
        .map(log -> LocalDate.ofInstant(log.time(), ZoneOffset.UTC))
        .distinct()
        .forEach(logRepository::createPartitionIfMissing);
    transactionTemplate.executeWithoutResult(status -> saveWithIssues(storable));
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return logQueryRepository.findRecent(req).stream().map(LogsVo.Get.Log::from).toList();
  }

  public LogsDto.Get.Counts.Res count(final LogsDto.Get.Counts.Req req) {
    final int slotSeconds = slotSecondsFor(req.seconds());
    final int slots = req.seconds() / slotSeconds;
    final long lastSlot = lastSlot(req.to(), slotSeconds);
    final long firstSlot = lastSlot - slots + 1;
    final Map<String, Map<String, long[]>> counts = new TreeMap<>();
    countBySlot(
            Instant.ofEpochSecond(firstSlot * slotSeconds),
            Instant.ofEpochSecond((lastSlot + 1) * slotSeconds),
            slotSeconds)
        .forEach(count ->
            counts.computeIfAbsent(count.app(), app -> new TreeMap<>())
                    .computeIfAbsent(count.level(), level -> new long[slots])[
                    Math.toIntExact(count.slot() - firstSlot)] =
                count.count());
    return new LogsDto.Get.Counts.Res(slotSeconds, firstSlot, lastSlot, counts);
  }

  public List<String> findRecentApps() {
    return logCountQueryRepository.findApps(
        TimeBuckets.floor(Instant.now().minus(RECENT_APPS_PERIOD), LogCountService.HOUR));
  }

  private List<LogsVo.Get.Counts.Count> countBySlot(
      final Instant from, final Instant to, final int slotSeconds) {
    return switch (sourceFor(slotSeconds)) {
      case LOG -> logQueryRepository.countBySlot(from, to, slotSeconds);
      case MINUTE ->
          logCountQueryRepository.countBySlot(
              from, to, slotSeconds, LogCountQueryRepository.Table.MINUTE);
      case HOUR ->
          logCountQueryRepository.countBySlot(
              from, to, slotSeconds, LogCountQueryRepository.Table.HOUR);
    };
  }

  static CountSource sourceFor(final int slotSeconds) {
    if (slotSeconds < MINUTE_SECONDS) {
      return CountSource.LOG;
    }
    if (slotSeconds < HOUR_SECONDS) {
      return CountSource.MINUTE;
    }
    return CountSource.HOUR;
  }

  static int slotSecondsFor(final int seconds) {
    return SLOT_SECONDS.stream()
        .filter(slotSeconds -> seconds / slotSeconds <= MAX_SLOTS)
        .findFirst()
        .orElseThrow();
  }

  private static long lastSlot(final Instant to, final int slotSeconds) {
    final long collectedUntil = Instant.now().getEpochSecond() - COLLECT_DELAY_SECONDS;
    final long end =
        Optional.ofNullable(to)
            .map(Instant::getEpochSecond)
            .filter(requested -> requested < collectedUntil)
            .orElse(collectedUntil);
    return end / slotSeconds - 1;
  }

  private void saveWithIssues(final LogsDto.Post.Req req) {
    final Map<LogsDto.Post.Log, Long> issueIds = issuesService.groupErrors(req);
    logRepository.saveAllAndFlush(
        req.logs().stream().map(log -> toEntity(req, log, issueIds.get(log))).toList());
    logCountService.add(req);
  }

  private static LogEntity toEntity(
      final LogsDto.Post.Req req, final LogsDto.Post.Log log, final Long issueId) {
    return LogEntity.builder()
        .loggedAt(log.time())
        .host(req.host())
        .app(req.app())
        .level(log.level())
        .logger(log.logger())
        .message(log.message())
        .issueId(issueId)
        .build();
  }
}
