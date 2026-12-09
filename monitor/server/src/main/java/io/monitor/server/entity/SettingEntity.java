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
  private Integer logRetentionDays;
  private String publicUrl;

  public static SettingEntity empty() {
    final SettingEntity setting = new SettingEntity();
    setting.id = ONLY_ID;
    return setting;
  }

  public void update(final Integer logRetentionDays, final String publicUrl) {
    if (logRetentionDays != null) {
      this.logRetentionDays = logRetentionDays;
    }
    if (publicUrl != null) {
      this.publicUrl = emptyToNull(publicUrl);
    }
  }

  private static String emptyToNull(final String value) {
    if (value.isEmpty()) {
      return null;
    }
    return value;
  }
}
