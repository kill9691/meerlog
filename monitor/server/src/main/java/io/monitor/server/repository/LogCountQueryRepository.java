package io.monitor.server.repository;

import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.jpa.impl.JPAQueryFactory;
import io.monitor.server.entity.QLogCountHourEntity;
import io.monitor.server.entity.QLogCountMinuteEntity;
import io.monitor.server.vo.LogsVo;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class LogCountQueryRepository {

  private static final QLogCountMinuteEntity minute = QLogCountMinuteEntity.logCountMinuteEntity;
  private static final QLogCountHourEntity hour = QLogCountHourEntity.logCountHourEntity;
  private static final Columns MINUTE_COLUMNS =
      new Columns(minute, minute.bucketAt, minute.app, minute.level, minute.count);
  private static final Columns HOUR_COLUMNS =
      new Columns(hour, hour.bucketAt, hour.app, hour.level, hour.count);

  private final JPAQueryFactory jpaQueryFactory;

  public LogCountQueryRepository(final JPAQueryFactory jpaQueryFactory) {
    this.jpaQueryFactory = jpaQueryFactory;
  }

  public enum Table {
    MINUTE,
    HOUR
  }

  public List<LogsVo.Get.Counts.Count> countBySlot(
      final Instant from, final Instant to, final int slotSeconds, final Table table) {
    final Columns columns = columnsOf(table);
    final NumberExpression<Long> slot =
        Expressions.numberTemplate(
            Long.class,
            "cast(floor(extract(epoch from {0}) / " + slotSeconds + ") as long)",
            columns.bucketAt());
    return jpaQueryFactory
        .select(
            Projections.constructor(
                LogsVo.Get.Counts.Count.class,
                columns.app(),
                columns.level(),
                slot,
                columns.count().sumLong()))
        .from(columns.table())
        .where(columns.bucketAt().goe(from), columns.bucketAt().lt(to))
        .groupBy(columns.app(), columns.level(), slot)
        .fetch();
  }

  public List<String> findApps(final Instant from) {
    return jpaQueryFactory
        .selectDistinct(hour.app)
        .from(hour)
        .where(hour.bucketAt.goe(from))
        .orderBy(hour.app.asc())
        .fetch();
  }

  public long sumCount(final String level, final Instant from, final Instant to) {
    return Optional.ofNullable(
            jpaQueryFactory
                .select(minute.count.sumLong())
                .from(minute)
                .where(minute.level.eq(level), minute.bucketAt.goe(from), minute.bucketAt.lt(to))
                .fetchOne())
        .orElse(0L);
  }

  @Transactional
  public long deleteBefore(final Instant oldestKept) {
    return jpaQueryFactory.delete(minute).where(minute.bucketAt.lt(oldestKept)).execute()
        + jpaQueryFactory.delete(hour).where(hour.bucketAt.lt(oldestKept)).execute();
  }

  private static Columns columnsOf(final Table table) {
    return switch (table) {
      case MINUTE -> MINUTE_COLUMNS;
      case HOUR -> HOUR_COLUMNS;
    };
  }

  private record Columns(
      EntityPath<?> table,
      DateTimePath<Instant> bucketAt,
      StringPath app,
      StringPath level,
      NumberPath<Long> count) {}
}
