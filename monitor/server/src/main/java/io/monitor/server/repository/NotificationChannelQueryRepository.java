package io.monitor.server.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.entity.QNotificationChannelEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationChannelQueryRepository {

  private static final QNotificationChannelEntity channel =
      QNotificationChannelEntity.notificationChannelEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public NotificationChannelQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<NotificationChannelEntity> findAll() {
    return jpaQueryFactory.selectFrom(channel).orderBy(channel.id.asc()).fetch();
  }

  public List<NotificationChannelEntity> findEnabled() {
    return jpaQueryFactory
        .selectFrom(channel)
        .where(channel.enabled.isTrue())
        .orderBy(channel.id.asc())
        .fetch();
  }

  public Optional<NotificationChannelEntity> findForUpdate(final long id) {
    return Optional.ofNullable(
        jpaQueryFactory
            .selectFrom(channel)
            .where(channel.id.eq(id))
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .fetchOne());
  }
}
