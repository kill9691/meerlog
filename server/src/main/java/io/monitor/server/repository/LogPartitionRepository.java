package io.monitor.server.repository;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class LogPartitionRepository {

  private static final DateTimeFormatter PARTITION_NAME =
      DateTimeFormatter.ofPattern("'log_'uuuuMMdd");
  private static final long CREATE_LOCK_KEY = 1L;

  private static final String CREATE =
      """
      CREATE TABLE IF NOT EXISTS %s PARTITION OF log
      FOR VALUES FROM ('%s 00:00:00+00') TO ('%s 00:00:00+00')
      """;

  private static final String SELECT_NAMES =
      """
      SELECT partition.relname
      FROM pg_inherits
      JOIN pg_class partition ON partition.oid = pg_inherits.inhrelid
      WHERE pg_inherits.inhparent = CAST('log' AS regclass)
      """;

  private final JdbcClient jdbcClient;

  public LogPartitionRepository(final JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Transactional
  public void createIfMissing(final LocalDate date) {
    final String name = PARTITION_NAME.format(date);
    if (exists(name)) {
      return;
    }
    jdbcClient
        .sql("SELECT pg_advisory_xact_lock(:key)")
        .param("key", CREATE_LOCK_KEY)
        .query()
        .singleRow();
    jdbcClient.sql(String.format(CREATE, name, date, date.plusDays(1))).update();
  }

  public List<LocalDate> findDates() {
    return jdbcClient.sql(SELECT_NAMES).query(String.class).list().stream()
        .map(name -> LocalDate.parse(name, PARTITION_NAME))
        .toList();
  }

  public void drop(final LocalDate date) {
    jdbcClient.sql("DROP TABLE IF EXISTS " + PARTITION_NAME.format(date)).update();
  }

  private boolean exists(final String name) {
    return jdbcClient
        .sql("SELECT to_regclass(:name) IS NOT NULL")
        .param("name", name)
        .query(Boolean.class)
        .single();
  }
}
