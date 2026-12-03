package io.monitor.server.service;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.repository.LogsRepository;
import io.monitor.server.vo.LogsVo;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogsService {

  private final LogsRepository logsRepository;

  public LogsService(final LogsRepository logsRepository) {
    this.logsRepository = logsRepository;
  }

  @Transactional
  public void save(final LogsDto.Post.Req req) {
    logsRepository.insertAll(req);
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return logsRepository.findRecent(req);
  }
}
