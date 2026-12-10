package io.monitor.server.entity;

import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@Builder
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CollectorHeartbeatAppEntity {

  private String name;

  @Enumerated(EnumType.STRING)
  private LogStatus logStatus;

  private Instant lastLogAt;

  @Enumerated(EnumType.STRING)
  private Health health;

  @Enumerated(EnumType.STRING)
  private LogFormatStatus logFormatStatus;

  @Convert(converter = FormatsConverter.class)
  private List<String> formats;

  public enum LogStatus {
    OK,
    NO_DIR,
    NO_FILE,
    READ_ERROR
  }

  public enum Health {
    UP,
    DOWN
  }

  public enum LogFormatStatus {
    AUTO,
    APPLIED,
    INVALID,
    NO_MATCH
  }
}
