package io.monitor.server.repository;

import io.monitor.server.entity.IssueEntity;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface IssueRepository extends JpaRepository<IssueEntity, Long> {

  // 이슈가 없을 때만 등록한다. 횟수는 등록 후 따로 더한다
  @Modifying
  @Query(
      """
      insert into IssueEntity
        (app, fingerprint, title, location, eventCount, firstSeen, lastSeen, hosts)
      values
        (:app, :fingerprint, :title, :location, 0L, :seenAt, :seenAt, :hosts)
      on conflict (app, fingerprint) do nothing
      """)
  void insertIfMissing(
      String app,
      String fingerprint,
      String title,
      String location,
      Instant seenAt,
      String[] hosts);
}
