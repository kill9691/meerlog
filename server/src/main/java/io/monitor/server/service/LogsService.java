package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.entity.LogEntity;
import io.monitor.server.repository.LogQueryRepository;
import io.monitor.server.repository.LogRepository;
import io.monitor.server.vo.LogsVo;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LogsService {

  private final LogRepository logRepository;
  private final LogQueryRepository logQueryRepository;
  private final IssuesService issuesService;
  private final TransactionTemplate transactionTemplate;

  public LogsService(
      final LogRepository logRepository,
      final LogQueryRepository logQueryRepository,
      final IssuesService issuesService,
      final TransactionTemplate transactionTemplate) {
    this.logRepository = logRepository;
    this.logQueryRepository = logQueryRepository;
    this.issuesService = issuesService;
    this.transactionTemplate = transactionTemplate;
  }

  public void save(final LogsDto.Post.Req req) {
    final LogsDto.Post.Req storable = req.withoutNul();
    storable.logs().stream()
        .map(log -> LocalDate.ofInstant(log.time(), ZoneOffset.UTC))
        .distinct()
        .forEach(logRepository::createPartitionIfMissing);
    transactionTemplate.executeWithoutResult(status -> saveWithIssues(storable));
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return logQueryRepository.findRecent(req).stream().map(LogsVo.Get.Log::from).toList();
  }

  private void saveWithIssues(final LogsDto.Post.Req req) {
    final Map<LogsDto.Post.Log, Long> issueIds = issuesService.groupErrors(req);
    logRepository.saveAll(
        req.logs().stream().map(log -> toEntity(req, log, issueIds.get(log))).toList());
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
