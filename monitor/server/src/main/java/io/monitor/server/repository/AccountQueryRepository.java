package io.monitor.server.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.AccountEntity;
import io.monitor.server.entity.QAccountEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class AccountQueryRepository {

  private static final QAccountEntity account = QAccountEntity.accountEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public AccountQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public Optional<AccountEntity> find() {
    return Optional.ofNullable(jpaQueryFactory.selectFrom(account).fetchOne());
  }

  public boolean updatePassword(
      final UUID sessionKey,
      final String newPasswordHash,
      final UUID newSessionKey,
      final Instant passwordChangedAt) {
    return jpaQueryFactory
            .update(account)
            .set(account.passwordHash, newPasswordHash)
            .set(account.sessionKey, newSessionKey)
            .set(account.passwordChangedAt, passwordChangedAt)
            .where(account.sessionKey.eq(sessionKey))
            .execute()
        > 0;
  }
}
