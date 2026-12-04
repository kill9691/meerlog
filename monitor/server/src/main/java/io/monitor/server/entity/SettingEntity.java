package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SettingEntity {

  public static final boolean ONLY_ID = true;

  @Id private Boolean id;
  private int logRetentionDays;

  public SettingEntity(final int logRetentionDays) {
    this.id = ONLY_ID;
    this.logRetentionDays = logRetentionDays;
  }
}
