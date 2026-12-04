package io.monitor.server.service;

import io.monitor.server.LogRetentionProperties;
import io.monitor.server.dto.SettingsDto;
import io.monitor.server.entity.SettingEntity;
import io.monitor.server.repository.SettingRepository;
import org.springframework.stereotype.Service;

@Service
public class SettingsService {

  private final SettingRepository settingRepository;
  private final LogRetentionProperties logRetentionProperties;

  public SettingsService(
      final SettingRepository settingRepository,
      final LogRetentionProperties logRetentionProperties) {
    this.settingRepository = settingRepository;
    this.logRetentionProperties = logRetentionProperties;
  }

  public SettingsDto.Get.Res find() {
    return new SettingsDto.Get.Res(
        settingRepository
            .findById(SettingEntity.ONLY_ID)
            .map(SettingEntity::getLogRetentionDays)
            .orElseGet(logRetentionProperties::days));
  }

  public void save(final SettingsDto.Put.Req req) {
    settingRepository.save(new SettingEntity(req.logRetentionDays()));
  }
}
