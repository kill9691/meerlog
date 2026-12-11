package io.monitor.server.entity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class IssueEntityTest {

  private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");
  private static final Instant T3 = Instant.parse("2026-12-03T00:00:00Z");
  private static final Instant T4 = Instant.parse("2026-12-04T00:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-05T00:00:00Z");

  private static IssueEntity issueSeenOnPc1() {
    final IssueEntity issue = new IssueEntity();
    issue.hide();
    issue.addEvents("PC1", 100, T1, T2, T2);
    return issue;
  }

  private static void assertIssue(
      final IssueEntity issue,
      final long eventCount,
      final Instant firstSeen,
      final Instant lastSeen,
      final String... hosts) {
    assertFalse(issue.isHidden());
    assertEquals(eventCount, issue.getEventCount());
    assertEquals(firstSeen, issue.getFirstSeen());
    assertEquals(lastSeen, issue.getLastSeen());
    assertArrayEquals(hosts, issue.getHosts());
  }

  @Test
  void 숨기지_않은_이슈는_누적한다() {
    final IssueEntity issue = issueSeenOnPc1();
    issue.addEvents("PC2", 2, T3, T4, NOW);
    assertIssue(issue, 102, T1, T4, "PC1", "PC2");
  }

  @Test
  void 숨긴_이슈는_새로_들어온_에러부터_다시_센다() {
    final IssueEntity issue = issueSeenOnPc1();
    issue.hide();
    issue.addEvents("PC2", 1, T3, T4, NOW);
    assertIssue(issue, 1, T3, T4, "PC2");
  }

  @Test
  void 숨긴_이슈가_다시_생기면_재발_시각은_로그_시각이_아닌_현재_시각이다() {
    final IssueEntity issue = issueSeenOnPc1();
    issue.hide();
    issue.addEvents("PC2", 1, T3, T4, NOW);
    assertEquals(NOW, issue.getReopenedAt());
  }

  @Test
  void 숨기지_않은_이슈는_재발_시각을_바꾸지_않는다() {
    final IssueEntity issue = issueSeenOnPc1();
    issue.addEvents("PC1", 1, T3, T4, NOW);
    assertEquals(T2, issue.getReopenedAt());
  }
}
