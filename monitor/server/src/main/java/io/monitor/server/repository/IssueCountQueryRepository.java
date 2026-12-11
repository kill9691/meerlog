package io.monitor.server.repository;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.QIssueCountEntity;
import io.monitor.server.vo.issues.IssuesTrendingVo;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class IssueCountQueryRepository {

  private static final QIssueCountEntity issueCount = QIssueCountEntity.issueCountEntity;
  private static final long ZERO = 0L;

  private final JPAQueryFactory jpaQueryFactory;

  public IssueCountQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<IssuesTrendingVo.Get.Count> sumByIssue(
      final Instant previousFrom, final Instant recentFrom) {
    final NumberExpression<Long> recent =
        new CaseBuilder()
            .when(issueCount.bucketAt.goe(recentFrom))
            .then(issueCount.count)
            .otherwise(ZERO)
            .sumLong();
    final NumberExpression<Long> previous =
        new CaseBuilder()
            .when(issueCount.bucketAt.lt(recentFrom))
            .then(issueCount.count)
            .otherwise(ZERO)
            .sumLong();
    return jpaQueryFactory
        .select(
            Projections.constructor(
                IssuesTrendingVo.Get.Count.class, issueCount.issueId, recent, previous))
        .from(issueCount)
        .where(issueCount.bucketAt.goe(previousFrom))
        .groupBy(issueCount.issueId)
        .fetch();
  }

  @Transactional
  public long deleteBefore(final Instant oldestKept) {
    return jpaQueryFactory.delete(issueCount).where(issueCount.bucketAt.lt(oldestKept)).execute();
  }
}
