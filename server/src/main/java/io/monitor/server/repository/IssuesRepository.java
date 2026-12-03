package io.monitor.server.repository;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.grouping.ErrorGroup;
import io.monitor.server.vo.IssuesVo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class IssuesRepository {

  private static final String ADD_EVENTS =
      """
      INSERT INTO issue
        (app, fingerprint, title, location, event_count, first_seen, last_seen, hosts)
      VALUES
        (:app, :fingerprint, :title, :location, :count, :first, :last, ARRAY[CAST(:host AS text)])
      ON CONFLICT (app, fingerprint) DO UPDATE SET
        event_count = issue.event_count + EXCLUDED.event_count,
        first_seen = LEAST(issue.first_seen, EXCLUDED.first_seen),
        last_seen = GREATEST(issue.last_seen, EXCLUDED.last_seen),
        hosts = CASE
          WHEN issue.hosts @> EXCLUDED.hosts THEN issue.hosts
          ELSE issue.hosts || EXCLUDED.hosts
        END
      RETURNING id
      """;

  private static final String SELECT_RECENT =
      """
      SELECT id, app, title, location, event_count, first_seen, last_seen, hosts
      FROM issue
      WHERE (CAST(:app AS text) IS NULL OR app = :app)
      ORDER BY last_seen DESC, id DESC
      LIMIT :limit
      """;

  private final JdbcClient jdbcClient;

  public IssuesRepository(final JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public long addEvents(
      final String app,
      final String host,
      final ErrorGroup group,
      final int count,
      final Instant first,
      final Instant last) {
    return jdbcClient
        .sql(ADD_EVENTS)
        .param("app", app)
        .param("fingerprint", group.fingerprint())
        .param("title", group.title())
        .param("location", group.location())
        .param("count", count)
        .param("first", Timestamp.from(first))
        .param("last", Timestamp.from(last))
        .param("host", host)
        .query(Long.class)
        .single();
  }

  public List<IssuesVo.Get.Issue> findRecent(final IssuesDto.Get.Req req) {
    return jdbcClient
        .sql(SELECT_RECENT)
        .param("app", req.app())
        .param("limit", req.limit())
        .query((rs, rowNumber) -> toIssue(rs))
        .list();
  }

  private static IssuesVo.Get.Issue toIssue(final ResultSet rs) throws SQLException {
    return new IssuesVo.Get.Issue(
        rs.getLong("id"),
        rs.getString("app"),
        rs.getString("title"),
        rs.getString("location"),
        rs.getLong("event_count"),
        rs.getTimestamp("first_seen").toInstant(),
        rs.getTimestamp("last_seen").toInstant(),
        List.of((String[]) rs.getArray("hosts").getArray()));
  }
}
