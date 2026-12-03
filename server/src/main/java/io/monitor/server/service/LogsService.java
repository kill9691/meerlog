package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.repository.LogPartitionRepository;
import io.monitor.server.repository.LogsRepository;
import io.monitor.server.vo.LogsVo;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LogsService {

  private final LogsRepository logsRepository;
  private final LogPartitionRepository logPartitionRepository;
  private final IssuesService issuesService;
  private final TransactionTemplate transactionTemplate;

  public LogsService(
      final LogsRepository logsRepository,
      final LogPartitionRepository logPartitionRepository,
      final IssuesService issuesService,
      final TransactionTemplate transactionTemplate) {
    this.logsRepository = logsRepository;
    this.logPartitionRepository = logPartitionRepository;
    this.issuesService = issuesService;
    this.transactionTemplate = transactionTemplate;
  }

  public void save(final LogsDto.Post.Req req) {
    final LogsDto.Post.Req storable = req.withoutNul();
    storable.logs().stream()
        .map(log -> LocalDate.ofInstant(log.time(), ZoneOffset.UTC))
        .distinct()
        .forEach(logPartitionRepository::createIfMissing);
    transactionTemplate.executeWithoutResult(
        status -> logsRepository.insertAll(storable, issuesService.groupErrors(storable)));
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return logsRepository.findRecent(req);
  }
}
