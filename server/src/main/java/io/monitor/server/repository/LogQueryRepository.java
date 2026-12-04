package io.monitor.server.repository;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.entity.LogEntity;
import io.monitor.server.entity.QLogEntity;
import io.monitor.server.vo.LogsVo;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Repository;

@Repository
public class LogQueryRepository {

  public static final int SLOT_SECONDS = 5;

  private static final QLogEntity log = QLogEntity.logEntity;
  private static final NumberExpression<Long> slot =
      Expressions.numberTemplate(
          Long.class,
          "cast(floor(extract(epoch from {0}) / " + SLOT_SECONDS + ") as long)",
          log.loggedAt);

  private final JPAQueryFactory jpaQueryFactory;

  public LogQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public List<LogEntity> findRecent(final LogsDto.Get.Req req) {
    return jpaQueryFactory
        .selectFrom(log)
        .where(
            log.loggedAt.goe(startOf(req)),
            whenPresent(req.to(), log.loggedAt::lt),
            olderThan(req.before(), req.beforeId()),
            whenPresent(req.app(), log.app::eq),
            whenPresent(req.host(), log.host::eq),
            whenPresent(req.level(), log.level::eq),
            whenPresent(req.keyword(), log.message::containsIgnoreCase),
            whenPresent(req.issueId(), log.issueId::eq))
        .orderBy(log.loggedAt.desc(), log.id.desc())
        .limit(req.limit())
        .fetch();
  }

  public List<LogsVo.Get.Counts.Count> countBySlot(final Instant from, final Instant to) {
    return jpaQueryFactory
        .select(
            Projections.constructor(
                LogsVo.Get.Counts.Count.class, log.app, log.level, slot, log.count()))
        .from(log)
        .where(log.loggedAt.goe(from), log.loggedAt.lt(to))
        .groupBy(log.app, log.level, slot)
        .fetch();
  }

  public List<String> findApps(final Instant from) {
    return jpaQueryFactory
        .selectDistinct(log.app)
        .from(log)
        .where(log.loggedAt.goe(from))
        .orderBy(log.app.asc())
        .fetch();
  }

  private static Instant startOf(final LogsDto.Get.Req req) {
    final Instant end = Optional.ofNullable(req.to()).orElseGet(Instant::now);
    return Optional.ofNullable(req.from()).orElse(end.minus(Duration.ofHours(req.hours())));
  }

  private static BooleanExpression olderThan(final Instant before, final Long beforeId) {
    if (before == null || beforeId == null) {
      return null;
    }
    return log.loggedAt.loe(before).and(log.loggedAt.lt(before).or(log.id.lt(beforeId)));
  }

  private static <T> BooleanExpression whenPresent(
      final T value, final Function<T, BooleanExpression> condition) {
    return Optional.ofNullable(value).map(condition).orElse(null);
  }
}
