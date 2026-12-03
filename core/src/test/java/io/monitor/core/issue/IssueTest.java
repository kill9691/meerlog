package io.monitor.core.issue;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class IssueTest {

    static final Instant T0 = Instant.parse("2026-12-03T00:00:00Z");

    Issue newIssue() {
        return Issue.open("demo-app", "fp", "java.lang.NullPointerException", "title", null,
                3, T0, T0.plusSeconds(10), "trace-1");
    }

    @Test
    void 발생_누적과_first_last_갱신() {
        Issue issue = newIssue();

        boolean regressed = issue.recordOccurrences(2, T0.minusSeconds(5), T0.plusSeconds(20), "trace-2");

        assertThat(regressed).isFalse();
        assertThat(issue.getEventCount()).isEqualTo(5);
        assertThat(issue.getFirstSeen()).isEqualTo(T0.minusSeconds(5));
        assertThat(issue.getLastSeen()).isEqualTo(T0.plusSeconds(20));
        assertThat(issue.getLastTraceId()).isEqualTo("trace-2");
    }

    @Test
    void 늦게_도착한_과거_로그는_lastSeen을_되돌리지_않음() {
        Issue issue = newIssue();

        issue.recordOccurrences(1, T0.plusSeconds(1), T0.plusSeconds(1), "old");

        assertThat(issue.getLastSeen()).isEqualTo(T0.plusSeconds(10));
        assertThat(issue.getLastTraceId()).isEqualTo("trace-1");
    }

    @Test
    void 해결_이후_발생하면_재발() {
        Issue issue = newIssue();
        issue.resolve(T0.plusSeconds(60));

        boolean regressed = issue.recordOccurrences(1, T0.plusSeconds(61), T0.plusSeconds(61), "t");

        assertThat(regressed).isTrue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.UNRESOLVED);
        assertThat(issue.getResolvedAt()).isNull();
        assertThat(issue.getRegressionCount()).isEqualTo(1);
    }

    @Test
    void 해결_이전_시각의_로그가_늦게_와도_재발_아님() {
        Issue issue = newIssue();
        issue.resolve(T0.plusSeconds(60));

        boolean regressed = issue.recordOccurrences(1, T0.plusSeconds(30), T0.plusSeconds(30), "t");

        assertThat(regressed).isFalse();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getEventCount()).isEqualTo(4);
    }

    @Test
    void 무시된_이슈는_계속_집계만() {
        Issue issue = newIssue();
        issue.ignore();

        boolean regressed = issue.recordOccurrences(1, T0.plusSeconds(100), T0.plusSeconds(100), "t");

        assertThat(regressed).isFalse();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.IGNORED);
        assertThat(issue.getEventCount()).isEqualTo(4);
    }
}
