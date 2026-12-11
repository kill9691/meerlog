package io.monitor.server.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.dto.IssuesDto;
import io.monitor.server.entity.IssueEntity;
import io.monitor.server.entity.QIssueEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class IssueQueryRepository {

  private static final QIssueEntity issue = QIssueEntity.issueEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public IssueQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<IssueEntity> findRecent(final IssuesDto.Get.Req req) {
    return jpaQueryFactory
        .selectFrom(issue)
        .where(
            issue.hidden.isFalse(), appEquals(req.app()), createdFrom(req.createdFrom()))
        .orderBy(issue.lastSeen.desc(), issue.id.desc())
        .limit(req.limit())
        .fetch();
  }

  public long countCreatedSince(final Instant since) {
    return Optional.ofNullable(
            jpaQueryFactory
                .select(issue.count())
                .from(issue)
                .where(issue.hidden.isFalse(), issue.createdAt.goe(since))
                .fetchOne())
        .orElse(0L);
  }

  public List<Long> findIdsCreatedOrReopenedSince(final Instant since) {
    return jpaQueryFactory
        .select(issue.id)
        .from(issue)
        .where(
            issue.hidden.isFalse(), issue.createdAt.goe(since).or(issue.reopenedAt.goe(since)))
        .fetch();
  }

  public List<IssueEntity> findVisible(final Collection<Long> ids) {
    if (ids.isEmpty()) {
      return List.of();
    }
    return jpaQueryFactory
        .selectFrom(issue)
        .where(issue.hidden.isFalse(), issue.id.in(ids))
        .fetch();
  }

  public Optional<IssueEntity> findForUpdate(final long id) {
    return findForUpdate(issue.id.eq(id));
  }

  public Optional<IssueEntity> findForUpdate(final String app, final String fingerprint) {
    return findForUpdate(issue.app.eq(app).and(issue.fingerprint.eq(fingerprint)));
  }

  private Optional<IssueEntity> findForUpdate(final BooleanExpression condition) {
    return Optional.ofNullable(
        jpaQueryFactory
            .selectFrom(issue)
            .where(condition)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .fetchOne());
  }

  private static BooleanExpression appEquals(final String app) {
    return Optional.ofNullable(app).map(issue.app::eq).orElse(null);
  }

  private static BooleanExpression createdFrom(final Instant from) {
    return Optional.ofNullable(from).map(issue.createdAt::goe).orElse(null);
  }
}
