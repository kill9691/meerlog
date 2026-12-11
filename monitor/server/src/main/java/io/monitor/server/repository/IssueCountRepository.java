package io.monitor.server.repository;

import io.monitor.server.entity.IssueCountEntity;
import io.monitor.server.entity.IssueCountId;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface IssueCountRepository extends Repository<IssueCountEntity, IssueCountId> {

  @Modifying
  @Query(
      """
      insert into IssueCountEntity c (issueId, bucketAt, count)
      values (:issueId, :bucketAt, :count)
      on conflict (issueId, bucketAt) do update set count = c.count + excluded.count
      """)
  int add(long issueId, Instant bucketAt, long count);
}
