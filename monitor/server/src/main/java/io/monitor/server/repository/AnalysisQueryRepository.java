package io.monitor.server.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.dto.AnalysesDto;
import io.monitor.server.entity.AnalysisEntity;
import io.monitor.server.entity.AnalysisEntity.Status;
import io.monitor.server.entity.QAnalysisEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class AnalysisQueryRepository {

  private static final QAnalysisEntity analysis = QAnalysisEntity.analysisEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public AnalysisQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<AnalysisEntity> findRecent(final AnalysesDto.Get.Req req) {
    return jpaQueryFactory
        .selectFrom(analysis)
        .where(issueEquals(req.issueId()))
        .orderBy(analysis.id.desc())
        .limit(req.limit())
        .fetch();
  }

  public Optional<AnalysisEntity> findForUpdate(final long id) {
    return Optional.ofNullable(
        jpaQueryFactory
            .selectFrom(analysis)
            .where(analysis.id.eq(id))
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .fetchOne());
  }

  public long countUnfinished() {
    return Optional.ofNullable(
            jpaQueryFactory.select(analysis.count()).from(analysis).where(unfinished()).fetchOne())
        .orElse(0L);
  }

  @Transactional
  public long failUnfinished(final String problem, final Instant now) {
    return jpaQueryFactory
        .update(analysis)
        .set(analysis.status, Status.FAILED)
        .set(analysis.problem, problem)
        .set(analysis.finishedAt, now)
        .where(unfinished())
        .execute();
  }

  @Transactional
  public long deleteBefore(final Instant oldestKept) {
    return jpaQueryFactory
        .delete(analysis)
        .where(analysis.finishedAt.isNotNull(), analysis.createdAt.lt(oldestKept))
        .execute();
  }

  private static BooleanExpression unfinished() {
    return analysis.status.in(Status.QUEUED, Status.RUNNING);
  }

  private static BooleanExpression issueEquals(final Long issueId) {
    return Optional.ofNullable(issueId).map(analysis.issueId::eq).orElse(null);
  }
}
