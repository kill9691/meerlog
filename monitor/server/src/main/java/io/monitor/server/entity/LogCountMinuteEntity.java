package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "log_count_minute")
@IdClass(LogCountId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LogCountMinuteEntity {

  @Id private Instant bucketAt;
  @Id private String app;
  @Id private String level;
  private long count;
}
