package io.monitor.server.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.entity.QCollectorEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class CollectorQueryRepository {

  private static final QCollectorEntity collector = QCollectorEntity.collectorEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public CollectorQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<CollectorEntity> findAllWithApps() {
    return jpaQueryFactory
        .selectFrom(collector)
        .leftJoin(collector.apps)
        .fetchJoin()
        .orderBy(collector.name.asc())
        .fetch();
  }

  public Optional<Long> findIdByToken(final String token) {
    return Optional.ofNullable(
        jpaQueryFactory
            .select(collector.id)
            .from(collector)
            .where(collector.token.eq(token))
            .fetchOne());
  }

  public Optional<CollectorEntity> findForUpdate(final long id) {
    return Optional.ofNullable(
        jpaQueryFactory
            .selectFrom(collector)
            .where(collector.id.eq(id))
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .fetchOne());
  }
}
