package io.monitor.core.detect;

import io.monitor.core.clickhouse.EpochNanos;
import io.monitor.core.grouping.Fingerprinter;
import io.monitor.core.grouping.Grouping;
import io.monitor.core.issue.Issue;
import io.monitor.core.issue.IssueDetectedEvent;
import io.monitor.core.issue.IssueDetectedEvent.Kind;
import io.monitor.core.issue.IssueRepository;
import io.monitor.core.issue.IssueStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 에러 한 페이지를 이슈에 반영. 한 트랜잭션 안에서 처리 키 기록 + 이슈 upsert를 같이 한다.
 * → 중간에 죽어도 "처리 키는 남았는데 집계는 안 된" 상태가 생기지 않는다.
 */
@Service
public class IssueIngestService {

    public record Result(int received, int fresh, int newIssues, int regressions) {
    }

    private record GroupKey(String serviceName, String fingerprint) {
    }

    /** 같은 이슈로 묶이는 이벤트 집계 */
    private static final class Agg {
        final Grouping grouping;
        final String exceptionType;
        long count;
        long firstNanos = Long.MAX_VALUE;
        long lastNanos = Long.MIN_VALUE;
        String lastTraceId;

        Agg(Grouping grouping, String exceptionType) {
            this.grouping = grouping;
            this.exceptionType = exceptionType;
        }

        void add(ErrorEvent e) {
            count++;
            firstNanos = Math.min(firstNanos, e.timestampNanos());
            if (e.timestampNanos() >= lastNanos) {
                lastNanos = e.timestampNanos();
                lastTraceId = e.traceId();
            }
        }
    }

    private final PollStateStore state;
    private final Fingerprinter fingerprinter;
    private final IssueRepository issues;
    private final ApplicationEventPublisher events;

    public IssueIngestService(PollStateStore state, Fingerprinter fingerprinter,
                              IssueRepository issues, ApplicationEventPublisher events) {
        this.state = state;
        this.fingerprinter = fingerprinter;
        this.issues = issues;
        this.events = events;
    }

    @Transactional
    public Result ingest(List<ErrorEvent> page) {
        state.lockForDetection();

        Set<Long> freshKeys = state.markProcessed(page);
        Map<GroupKey, Agg> groups = new LinkedHashMap<>();
        for (ErrorEvent e : page) {
            if (!freshKeys.remove(e.eventKey())) {
                continue;   // lookback 재조회로 다시 읽힌 로그 (또는 같은 페이지 내 중복 키)
            }
            Grouping g = fingerprinter.group(e.exceptionType(), e.exceptionMessage(), e.stacktrace(), e.body());
            groups.computeIfAbsent(new GroupKey(e.serviceName(), g.fingerprint()), k -> new Agg(g, e.exceptionType()))
                    .add(e);
        }

        int fresh = 0;
        int newIssues = 0;
        int regressions = 0;
        for (var entry : groups.entrySet()) {
            GroupKey key = entry.getKey();
            Agg agg = entry.getValue();
            fresh += (int) agg.count;

            var first = EpochNanos.toInstant(agg.firstNanos);
            var last = EpochNanos.toInstant(agg.lastNanos);
            var existing = issues.findByServiceNameAndFingerprint(key.serviceName(), key.fingerprint());

            if (existing.isEmpty()) {
                Issue issue = issues.save(Issue.open(key.serviceName(), key.fingerprint(), agg.exceptionType,
                        agg.grouping.title(), agg.grouping.culprit(), agg.count, first, last, agg.lastTraceId));
                newIssues++;
                publish(Kind.NEW, issue);
            } else {
                Issue issue = existing.get();
                boolean regressed = issue.recordOccurrences(agg.count, first, last, agg.lastTraceId);
                if (regressed) {
                    regressions++;
                    publish(Kind.REGRESSED, issue);
                }
            }
        }
        return new Result(page.size(), fresh, newIssues, regressions);
    }

    private void publish(Kind kind, Issue issue) {
        if (issue.getStatus() == IssueStatus.IGNORED) {
            return;
        }
        events.publishEvent(new IssueDetectedEvent(kind, issue.getId(), issue.getServiceName(),
                issue.getTitle(), issue.getEventCount()));
    }
}
