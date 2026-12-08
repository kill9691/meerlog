package io.monitor.server.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.CollectorHeartbeatEntity;
import io.monitor.server.entity.QCollectorHeartbeatEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class CollectorHeartbeatQueryRepository {

  private static final QCollectorHeartbeatEntity heartbeat =
      QCollectorHeartbeatEntity.collectorHeartbeatEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public CollectorHeartbeatQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<CollectorHeartbeatEntity> findAllWithApps() {
    return jpaQueryFactory
        .selectFrom(heartbeat)
        .distinct()
        .leftJoin(heartbeat.apps)
        .fetchJoin()
        .fetch();
  }

  public Optional<CollectorHeartbeatEntity> find(final long collectorId, final String host) {
    return Optional.ofNullable(
        jpaQueryFactory
            .selectFrom(heartbeat)
            .where(heartbeat.collectorId.eq(collectorId), heartbeat.host.eq(host))
            .fetchOne());
  }

  public List<CollectorHeartbeatEntity> findReceivedBefore(
      final long collectorId, final Instant time) {
    return jpaQueryFactory
        .selectFrom(heartbeat)
        .where(heartbeat.collectorId.eq(collectorId), heartbeat.receivedAt.lt(time))
        .fetch();
  }
}
