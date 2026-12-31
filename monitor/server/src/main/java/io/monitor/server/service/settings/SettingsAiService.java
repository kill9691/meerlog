package io.monitor.server.service.settings;

import io.monitor.server.analysis.AiClient;
import io.monitor.server.analysis.AiConfig;
import io.monitor.server.analysis.AiException;
import io.monitor.server.dto.settings.SettingsAiDto;
import io.monitor.server.entity.AiSettingEntity;
import io.monitor.server.repository.AiSettingRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SettingsAiService {

  private static final Logger log = LoggerFactory.getLogger(SettingsAiService.class);

  private final AiSettingRepository aiSettingRepository;
  private final AiClient aiClient;

  public SettingsAiService(
      final AiSettingRepository aiSettingRepository, final AiClient aiClient) {
    this.aiSettingRepository = aiSettingRepository;
    this.aiClient = aiClient;
  }

  public SettingsAiDto.Get.Res find() {
    return aiSettingRepository
        .findById(AiSettingEntity.ONLY_ID)
        .map(
            setting ->
                new SettingsAiDto.Get.Res(
                    setting.getBaseUrl(), setting.getModel(), setting.getApiKey() != null))
        .orElseGet(() -> new SettingsAiDto.Get.Res(null, null, false));
  }

  public Optional<AiConfig> findConfig() {
    return aiSettingRepository
        .findById(AiSettingEntity.ONLY_ID)
        .map(
            setting ->
                new AiConfig(setting.getBaseUrl(), setting.getModel(), setting.getApiKey()));
  }

  @Transactional
  public void save(final SettingsAiDto.Put.Req req) {
    if (req.baseUrl().isEmpty()) {
      aiSettingRepository.deleteById(AiSettingEntity.ONLY_ID);
      return;
    }
    final AiSettingEntity setting =
        aiSettingRepository.findById(AiSettingEntity.ONLY_ID).orElseGet(AiSettingEntity::empty);
    setting.update(req.baseUrl(), req.model(), req.apiKey());
    aiSettingRepository.save(setting);
  }

  public SettingsAiDto.Post.Test.Res test() {
    final AiConfig config =
        findConfig().orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT));
    try {
      aiClient.test(config);
      return new SettingsAiDto.Post.Test.Res(true, null);
    } catch (final AiException e) {
      log.info("AI 연결 테스트 실패: {}", e.getMessage());
      return new SettingsAiDto.Post.Test.Res(false, e.getMessage());
    }
  }
}
