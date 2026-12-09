package io.monitor.server.service;

import io.monitor.server.LogRetentionProperties;
import io.monitor.server.dto.SettingsDto;
import io.monitor.server.entity.SettingEntity;
import io.monitor.server.repository.SettingRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    final Optional<SettingEntity> setting = settingRepository.findById(SettingEntity.ONLY_ID);
    return new SettingsDto.Get.Res(
        setting
            .map(SettingEntity::getLogRetentionDays)
            .orElseGet(logRetentionProperties::days),
        setting.map(SettingEntity::getPublicUrl).orElse(null));
  }

  @Transactional
  public void save(final SettingsDto.Put.Req req) {
    final SettingEntity setting =
        settingRepository.findById(SettingEntity.ONLY_ID).orElseGet(SettingEntity::empty);
    setting.update(req.logRetentionDays(), req.publicUrl());
    settingRepository.save(setting);
  }
}
