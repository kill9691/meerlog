package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.repository.LogPartitionRepository;
import io.monitor.server.repository.LogsRepository;
import io.monitor.server.vo.LogsVo;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogsService {

  private final LogsRepository logsRepository;
  private final LogPartitionRepository logPartitionRepository;

  public LogsService(
      final LogsRepository logsRepository, final LogPartitionRepository logPartitionRepository) {
    this.logsRepository = logsRepository;
    this.logPartitionRepository = logPartitionRepository;
  }

  @Transactional
  public void save(final LogsDto.Post.Req req) {
    req.logs().stream()
        .map(log -> LocalDate.ofInstant(log.time(), ZoneOffset.UTC))
        .distinct()
        .sorted()
        .forEach(logPartitionRepository::createIfMissing);
    logsRepository.insertAll(req);
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return logsRepository.findRecent(req);
  }
}
