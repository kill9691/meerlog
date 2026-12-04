package io.monitor.server.repository;

import io.monitor.server.entity.LogEntity;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.query.Procedure;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface LogRepository extends JpaRepository<LogEntity, Long> {

  // JPA로 파티션을 만들 수 없어 DB 프로시저를 호출한다 (V6)
  @Transactional
  @Procedure("create_log_partition")
  void createPartitionIfMissing(@Param("day") LocalDate day);

  // 보관 기간이 지난 파티션을 지운다 (V6)
  @Transactional
  @Procedure("drop_log_partitions_before")
  void dropPartitionsBefore(@Param("oldest_kept") LocalDate oldestKept);
}
