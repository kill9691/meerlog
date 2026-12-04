package io.monitor.server.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.QTokenEntity;
import io.monitor.server.entity.TokenEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class TokenQueryRepository {

  private static final QTokenEntity token = QTokenEntity.tokenEntity;

  private final JPAQueryFactory jpaQueryFactory;

  public TokenQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<TokenEntity> findRecent() {
    return jpaQueryFactory.selectFrom(token).orderBy(token.id.desc()).fetch();
  }

  public Optional<TokenEntity> findByHash(final String hash) {
    return Optional.ofNullable(
        jpaQueryFactory.selectFrom(token).where(token.hash.eq(hash)).fetchOne());
  }

  public void updateLastUsedAt(final long id, final Instant usedAt) {
    jpaQueryFactory.update(token).set(token.lastUsedAt, usedAt).where(token.id.eq(id)).execute();
  }

  public boolean delete(final long id) {
    return jpaQueryFactory.delete(token).where(token.id.eq(id)).execute() > 0;
  }
}
