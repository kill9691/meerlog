package io.monitor.server.service;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.grouping.ErrorGrouper;
import io.monitor.server.repository.IssuesRepository;
import io.monitor.server.vo.IssuesVo;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class IssuesService {

  private static final String ERROR_LEVEL = "ERROR";

  private final IssuesRepository issuesRepository;

  public IssuesService(final IssuesRepository issuesRepository) {
    this.issuesRepository = issuesRepository;
  }

  public Map<LogsDto.Post.Log, Long> groupErrors(final LogsDto.Post.Req req) {
    final TreeMap<String, List<LogsDto.Post.Log>> errorsInLockOrder =
        req.logs().stream()
            .filter(log -> ERROR_LEVEL.equals(log.level()))
            .collect(
                Collectors.groupingBy(
                    log -> ErrorGrouper.group(log.message()).fingerprint(),
                    TreeMap::new,
                    Collectors.toList()));
    final Map<LogsDto.Post.Log, Long> issueIds = new HashMap<>();
    for (final List<LogsDto.Post.Log> errors : errorsInLockOrder.values()) {
      final long issueId = addEvents(req, errors);
      errors.forEach(error -> issueIds.put(error, issueId));
    }
    return issueIds;
  }

  public List<IssuesVo.Get.Issue> findRecent(final IssuesDto.Get.Req req) {
    return issuesRepository.findRecent(req);
  }

  private long addEvents(final LogsDto.Post.Req req, final List<LogsDto.Post.Log> errors) {
    final List<Instant> times = errors.stream().map(LogsDto.Post.Log::time).sorted().toList();
    return issuesRepository.addEvents(
        req.app(),
        req.host(),
        ErrorGrouper.group(errors.getFirst().message()),
        errors.size(),
        times.getFirst(),
        times.getLast());
  }
}
