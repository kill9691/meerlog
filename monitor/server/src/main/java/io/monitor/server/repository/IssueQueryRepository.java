package io.monitor.server.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.dto.IssuesDto;
import io.monitor.server.entity.IssueEntity;
import io.monitor.server.entity.QIssueEntity;
import jakarta.persistence.LockModeType;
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
        .where(issue.hidden.isFalse(), appEquals(req.app()))
        .orderBy(issue.lastSeen.desc(), issue.id.desc())
        .limit(req.limit())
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
}
