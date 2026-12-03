package io.monitor.server.repository;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.vo.LogsVo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LogsRepository {

  private static final String INSERT =
      """
      INSERT INTO log (logged_at, host, app, level, logger, message, issue_id)
      VALUES (?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String SELECT_RECENT =
      """
      SELECT id, logged_at, host, app, level, logger, message, issue_id
      FROM log
      WHERE logged_at >= :from
        AND (CAST(:app AS text) IS NULL OR app = :app)
        AND (CAST(:host AS text) IS NULL OR host = :host)
        AND (CAST(:level AS text) IS NULL OR level = :level)
        AND (CAST(:issueId AS bigint) IS NULL OR issue_id = :issueId)
      ORDER BY logged_at DESC, id DESC
      LIMIT :limit
      """;

  private final JdbcTemplate jdbcTemplate;
  private final JdbcClient jdbcClient;

  public LogsRepository(final JdbcTemplate jdbcTemplate, final JdbcClient jdbcClient) {
    this.jdbcTemplate = jdbcTemplate;
    this.jdbcClient = jdbcClient;
  }

  public void insertAll(final LogsDto.Post.Req req, final Map<LogsDto.Post.Log, Long> issueIds) {
    final List<Object[]> rows =
        req.logs().stream().map(log -> toRow(req, log, issueIds.get(log))).toList();
    jdbcTemplate.batchUpdate(INSERT, rows);
  }

  public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
    return jdbcClient
        .sql(SELECT_RECENT)
        .param("from", Timestamp.from(Instant.now().minus(Duration.ofHours(req.hours()))))
        .param("app", req.app())
        .param("host", req.host())
        .param("level", req.level())
        .param("issueId", req.issueId())
        .param("limit", req.limit())
        .query((rs, rowNumber) -> toLog(rs))
        .list();
  }

  private static Object[] toRow(
      final LogsDto.Post.Req req, final LogsDto.Post.Log log, final Long issueId) {
    return new Object[] {
      Timestamp.from(log.time()),
      req.host(),
      req.app(),
      log.level(),
      log.logger(),
      log.message(),
      issueId
    };
  }

  private static LogsVo.Get.Log toLog(final ResultSet rs) throws SQLException {
    return new LogsVo.Get.Log(
        rs.getLong("id"),
        rs.getTimestamp("logged_at").toInstant(),
        rs.getString("host"),
        rs.getString("app"),
        rs.getString("level"),
        rs.getString("logger"),
        rs.getString("message"),
        rs.getObject("issue_id", Long.class));
  }
}
