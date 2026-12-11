package io.monitor.server.service;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.entity.IssueEntity;
import io.monitor.server.grouping.ErrorGroup;
import io.monitor.server.grouping.ErrorGrouper;
import io.monitor.server.notification.NotificationEvent;
import io.monitor.server.repository.IssueCountRepository;
import io.monitor.server.repository.IssueQueryRepository;
import io.monitor.server.repository.IssueRepository;
import io.monitor.server.vo.IssuesVo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IssuesService {

  public static final Duration COUNT_BUCKET = Duration.ofMinutes(10);
  private static final String ERROR_LEVEL = "ERROR";

  private final IssueRepository issueRepository;
  private final IssueQueryRepository issueQueryRepository;
  private final IssueCountRepository issueCountRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;

  public IssuesService(
      final IssueRepository issueRepository,
      final IssueQueryRepository issueQueryRepository,
      final IssueCountRepository issueCountRepository,
      final ApplicationEventPublisher eventPublisher,
      final Clock clock) {
    this.issueRepository = issueRepository;
    this.issueQueryRepository = issueQueryRepository;
    this.issueCountRepository = issueCountRepository;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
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
    return issueQueryRepository.findRecent(req).stream().map(IssuesVo.Get.Issue::from).toList();
  }

  public Optional<IssuesVo.Get.Issue> findById(final long id) {
    return issueRepository.findById(id).map(IssuesVo.Get.Issue::from);
  }

  @Transactional
  public void hide(final long id) {
    issueQueryRepository
        .findForUpdate(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
        .hide();
  }

  private long addEvents(final LogsDto.Post.Req req, final List<LogsDto.Post.Log> errors) {
    final List<Instant> times = errors.stream().map(LogsDto.Post.Log::time).sorted().toList();
    final ErrorGroup group = ErrorGrouper.group(errors.getFirst().message());
    final Optional<IssueEntity> found =
        issueQueryRepository.findForUpdate(req.app(), group.fingerprint());
    final boolean created = found.isEmpty() && insertIfMissing(req, group, times.getFirst());
    final IssueEntity issue =
        found.orElseGet(
            () -> issueQueryRepository.findForUpdate(req.app(), group.fingerprint()).orElseThrow());
    final boolean reopened = issue.isHidden();
    issue.addEvents(
        req.host(), errors.size(), times.getFirst(), times.getLast(), clock.instant());
    countByBucket(times)
        .forEach((bucketAt, count) -> issueCountRepository.add(issue.getId(), bucketAt, count));
    if (created || reopened) {
      eventPublisher.publishEvent(
          new NotificationEvent.Issue(
              reopened,
              issue.getId(),
              issue.getApp(),
              issue.getTitle(),
              issue.getLocation(),
              req.host()));
    }
    return issue.getId();
  }

  static TreeMap<Instant, Long> countByBucket(final List<Instant> times) {
    return times.stream()
        .collect(
            Collectors.groupingBy(
                time -> TimeBuckets.floor(time, COUNT_BUCKET), TreeMap::new, Collectors.counting()));
  }

  private boolean insertIfMissing(
      final LogsDto.Post.Req req, final ErrorGroup group, final Instant seenAt) {
    return issueRepository.insertIfMissing(
            req.app(),
            group.fingerprint(),
            group.title(),
            group.location(),
            seenAt,
            new String[] {req.host()})
        > 0;
  }
}
