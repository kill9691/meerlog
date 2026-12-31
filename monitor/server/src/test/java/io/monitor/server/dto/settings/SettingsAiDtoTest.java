package io.monitor.server.dto.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.monitor.server.entity.AiSettingEntity;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SettingsAiDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  @ParameterizedTest
  @CsvSource({
    "http://10.0.0.5:11434/v1,http://10.0.0.5:11434/v1",
    "http://ollama:11434/v1/,http://ollama:11434/v1",
    "https://ai.example.com/v1/chat/completions,https://ai.example.com/v1"
  })
  void 주소_끝의_필요_없는_부분을_지운다(final String url, final String saved) {
    final SettingsAiDto.Put.Req req = new SettingsAiDto.Put.Req(url, " qwen3 ", "");
    assertEquals(saved, req.baseUrl());
    assertEquals("qwen3", req.model());
    assertNull(req.apiKey());
    assertEquals(0, VALIDATOR.validate(req).size());
  }

  @ParameterizedTest
  @CsvSource({
    "file:///etc/passwd,m,",
    "http://,m,",
    "http://a b/v1,m,",
    "http://ai/v1,'',",
    "http://ai/v1,m,한글키",
    ",m,"
  })
  void 잘못된_값은_받지_않는다(final String url, final String model, final String key) {
    assertFalse(VALIDATOR.validate(new SettingsAiDto.Put.Req(url, model, key)).isEmpty());
  }

  @Test
  void 비우면_끄는_요청으로_받는다() {
    assertEquals(0, VALIDATOR.validate(new SettingsAiDto.Put.Req("", "", null)).size());
  }

  @Test
  void 저장한_키는_주소가_같을_때만_남는다() {
    final AiSettingEntity setting = AiSettingEntity.empty();
    setting.update("http://a/v1", "m", "key");
    setting.update("http://a/v1", "m2", null);
    assertEquals("key", setting.getApiKey());
    setting.update("http://b/v1", "m2", null);
    assertNull(setting.getApiKey());
  }

  @Test
  void 키는_글로_남기지_않는다() {
    assertFalse(new SettingsAiDto.Put.Req("http://a", "m", "sk-1").toString().contains("sk-1"));
  }
}
