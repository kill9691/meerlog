package io.monitor.server.service.issues;

import io.monitor.server.dto.issues.IssuesTrendingDto;
import io.monitor.server.entity.IssueEntity;
import io.monitor.server.repository.IssueCountQueryRepository;
import io.monitor.server.repository.IssueQueryRepository;
import io.monitor.server.service.IssuesService;
import io.monitor.server.service.TimeBuckets;
import io.monitor.server.vo.issues.IssuesTrendingVo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class IssuesTrendingService {

  private static final Duration RECENT_PERIOD = Duration.ofHours(1);
  private static final Duration PREVIOUS_PERIOD = Duration.ofHours(24);
  private static final Duration NEW_PERIOD = Duration.ofHours(24);
  private static final long PREVIOUS_HOURS = PREVIOUS_PERIOD.toHours();
  private static final long SURGING_MIN_COUNT = 10;
  private static final double SURGING_RATIO = 3.0;
  private static final Comparator<IssuesTrendingVo.Get.Issue> ORDER =
      Comparator.comparingLong(IssuesTrendingVo.Get.Issue::recentCount)
          .thenComparing(IssuesTrendingVo.Get.Issue::lastSeen)
          .thenComparingLong(IssuesTrendingVo.Get.Issue::id)
          .reversed();

  private final IssueQueryRepository issueQueryRepository;
  private final IssueCountQueryRepository issueCountQueryRepository;
  private final Clock clock;

  public IssuesTrendingService(
      final IssueQueryRepository issueQueryRepository,
      final IssueCountQueryRepository issueCountQueryRepository,
      final Clock clock) {
    this.issueQueryRepository = issueQueryRepository;
    this.issueCountQueryRepository = issueCountQueryRepository;
    this.clock = clock;
  }

  public List<IssuesTrendingVo.Get.Issue> findTrending(final IssuesTrendingDto.Get.Req req) {
    final Instant now = clock.instant();
    final Instant recentFrom = recentFrom(now);
    final Instant changedSince = now.minus(NEW_PERIOD);
    final Map<Long, IssuesTrendingVo.Get.Count> counts =
        issueCountQueryRepository.sumByIssue(recentFrom.minus(PREVIOUS_PERIOD), recentFrom).stream()
            .collect(Collectors.toMap(IssuesTrendingVo.Get.Count::issueId, Function.identity()));
    final Set<Long> ids = new HashSet<>();
    counts.values().stream()
        .filter(count -> isSurging(count.recentCount(), hourlyAverage(count.previousCount())))
        .forEach(count -> ids.add(count.issueId()));
    ids.addAll(issueQueryRepository.findIdsCreatedOrReopenedSince(changedSince));
    return issueQueryRepository.findVisible(ids).stream()
        .map(
            issue ->
                toTrending(
                    issue,
                    Optional.ofNullable(counts.get(issue.getId()))
                        .orElseGet(() -> new IssuesTrendingVo.Get.Count(issue.getId(), 0, 0)),
                    changedSince))
        .filter(issue -> !issue.kinds().isEmpty())
        .sorted(ORDER)
        .limit(req.limit())
        .toList();
  }

  static Instant recentFrom(final Instant now) {
    return TimeBuckets.floor(now, IssuesService.COUNT_BUCKET)
        .minus(RECENT_PERIOD)
        .plus(IssuesService.COUNT_BUCKET);
  }

  static double hourlyAverage(final long previousCount) {
    return (double) previousCount / PREVIOUS_HOURS;
  }

  static boolean isSurging(final long recentCount, final double hourlyAverage) {
    return recentCount >= SURGING_MIN_COUNT && recentCount >= SURGING_RATIO * hourlyAverage;
  }

  static List<IssuesTrendingVo.Get.Kind> kindsOf(
      final IssueEntity issue,
      final long recentCount,
      final double hourlyAverage,
      final Instant changedSince) {
    final List<IssuesTrendingVo.Get.Kind> kinds = new ArrayList<>();
    if (isSurging(recentCount, hourlyAverage)) {
      kinds.add(IssuesTrendingVo.Get.Kind.SURGING);
    }
    if (isAtOrAfter(issue.getReopenedAt(), changedSince)) {
      kinds.add(IssuesTrendingVo.Get.Kind.REOPENED);
    }
    if (isAtOrAfter(issue.getCreatedAt(), changedSince)) {
      kinds.add(IssuesTrendingVo.Get.Kind.NEW);
    }
    return List.copyOf(kinds);
  }

  private static IssuesTrendingVo.Get.Issue toTrending(
      final IssueEntity issue, final IssuesTrendingVo.Get.Count count, final Instant changedSince) {
    final double hourlyAverage = hourlyAverage(count.previousCount());
    return IssuesTrendingVo.Get.Issue.from(
        issue,
        kindsOf(issue, count.recentCount(), hourlyAverage, changedSince),
        count.recentCount(),
        hourlyAverage);
  }

  private static boolean isAtOrAfter(final Instant time, final Instant since) {
    return time != null && !time.isBefore(since);
  }
}
