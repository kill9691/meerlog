package io.monitor.server.repository;

import io.monitor.server.entity.LogCountId;
import io.monitor.server.entity.LogCountMinuteEntity;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface LogCountRepository extends Repository<LogCountMinuteEntity, LogCountId> {

  @Modifying
  @Query(
      """
      insert into LogCountMinuteEntity c (bucketAt, app, level, count)
      values (:bucketAt, :app, :level, :count)
      on conflict (bucketAt, app, level) do update set count = c.count + excluded.count
      """)
  int addMinute(Instant bucketAt, String app, String level, long count);

  @Modifying
  @Query(
      """
      insert into LogCountHourEntity c (bucketAt, app, level, count)
      values (:bucketAt, :app, :level, :count)
      on conflict (bucketAt, app, level) do update set count = c.count + excluded.count
      """)
  int addHour(Instant bucketAt, String app, String level, long count);
}
