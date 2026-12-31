package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ai_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiSettingEntity {

  public static final boolean ONLY_ID = true;

  @Id private Boolean id;
  private String baseUrl;
  private String model;
  private String apiKey;

  public static AiSettingEntity empty() {
    final AiSettingEntity setting = new AiSettingEntity();
    setting.id = ONLY_ID;
    return setting;
  }

  public void update(final String baseUrl, final String model, final String apiKey) {
    if (apiKey != null) {
      this.apiKey = apiKey;
    } else if (!baseUrl.equals(this.baseUrl)) {
      // 저장해 둔 키를 다른 서버로 보내지 않는다
      this.apiKey = null;
    }
    this.baseUrl = baseUrl;
    this.model = model;
  }
}
