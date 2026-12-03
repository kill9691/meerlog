package io.monitor.core.issue;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Entity
@Table(name = "issue")
public class Issue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(nullable = false, length = 64)
    private String fingerprint;

    @Column(name = "exception_type", length = 500)
    private String exceptionType;

    @Column(nullable = false, length = 1000)
    private String title;

    @Column(length = 1000)
    private String culprit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssueStatus status;

    @Column(name = "event_count", nullable = false)
    private long eventCount;

    @Column(name = "first_seen", nullable = false)
    private Instant firstSeen;

    @Column(name = "last_seen", nullable = false)
    private Instant lastSeen;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "regression_count", nullable = false)
    private int regressionCount;

    @Column(name = "last_trace_id", length = 32)
    private String lastTraceId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Issue() {
    }

    public static Issue open(String serviceName, String fingerprint, @Nullable String exceptionType,
                             String title, @Nullable String culprit,
                             long count, Instant firstSeen, Instant lastSeen, @Nullable String lastTraceId) {
        Issue issue = new Issue();
        issue.serviceName = serviceName;
        issue.fingerprint = fingerprint;
        issue.exceptionType = exceptionType;
        issue.title = title;
        issue.culprit = culprit;
        issue.status = IssueStatus.UNRESOLVED;
        issue.eventCount = count;
        issue.firstSeen = firstSeen;
        issue.lastSeen = lastSeen;
        issue.lastTraceId = lastTraceId;
        return issue;
    }

    /**
     * 새 발생 반영.
     *
     * @return 재발이면 true (RESOLVED 상태에서 해결 시각 이후에 발생)
     */
    public boolean recordOccurrences(long count, Instant first, Instant last, @Nullable String traceId) {
        eventCount += count;
        if (first.isBefore(firstSeen)) {
            firstSeen = first;
        }
        if (last.isAfter(lastSeen)) {
            lastSeen = last;
            lastTraceId = traceId;
        }
        if (status == IssueStatus.RESOLVED && resolvedAt != null && last.isAfter(resolvedAt)) {
            status = IssueStatus.UNRESOLVED;
            resolvedAt = null;
            regressionCount++;
            return true;
        }
        return false;
    }

    public void resolve(Instant at) {
        status = IssueStatus.RESOLVED;
        resolvedAt = at;
    }

    public void ignore() {
        status = IssueStatus.IGNORED;
    }

    public void reopen() {
        status = IssueStatus.UNRESOLVED;
        resolvedAt = null;
    }

    public Long getId() { return id; }
    public String getServiceName() { return serviceName; }
    public String getFingerprint() { return fingerprint; }
    public String getExceptionType() { return exceptionType; }
    public String getTitle() { return title; }
    public String getCulprit() { return culprit; }
    public IssueStatus getStatus() { return status; }
    public long getEventCount() { return eventCount; }
    public Instant getFirstSeen() { return firstSeen; }
    public Instant getLastSeen() { return lastSeen; }
    public Instant getResolvedAt() { return resolvedAt; }
    public int getRegressionCount() { return regressionCount; }
    public String getLastTraceId() { return lastTraceId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
