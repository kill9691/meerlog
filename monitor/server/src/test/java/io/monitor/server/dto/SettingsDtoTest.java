package io.monitor.server.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SettingsDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  private static boolean isValid(final Integer logRetentionDays, final String publicUrl) {
    return VALIDATOR.validate(new SettingsDto.Put.Req(logRetentionDays, publicUrl)).isEmpty();
  }

  private static boolean isValidPublicUrl(final String publicUrl) {
    return isValid(null, publicUrl);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"https://meerlog.example.com", "http://10.0.0.5:8081/meerlog/", "http://pc2", ""})
  void 올바른_Meerlog_주소(final String publicUrl) {
    assertTrue(isValidPublicUrl(publicUrl));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "meerlog.example.com", "ftp://a", "https://", "https://a b", "https://a\n", " ", "/", "//"
      })
  void 잘못된_Meerlog_주소(final String publicUrl) {
    assertFalse(isValidPublicUrl(publicUrl));
  }

  @Test
  void 두_값_모두_선택이다() {
    assertTrue(isValid(null, null));
    assertTrue(isValid(30, null));
    assertTrue(isValid(null, "https://a"));
  }

  @Test
  void 보관_기간은_값이_있을_때만_범위를_본다() {
    assertTrue(isValid(1, null));
    assertTrue(isValid(3650, null));
    assertFalse(isValid(0, null));
    assertFalse(isValid(3651, null));
  }

  @Test
  void 빈_주소는_지우기로_남기고_끝의_슬래시는_뗀다() {
    assertNull(new SettingsDto.Put.Req(null, null).publicUrl());
    assertEquals("", new SettingsDto.Put.Req(null, "").publicUrl());
    assertEquals(
        "https://meerlog.example.com/a",
        new SettingsDto.Put.Req(null, "https://meerlog.example.com/a//").publicUrl());
  }

  @Test
  void 주소는_500자까지다() {
    final String prefix = "https://a/";
    assertTrue(isValidPublicUrl(prefix + "a".repeat(500 - prefix.length())));
    assertFalse(isValidPublicUrl(prefix + "a".repeat(501 - prefix.length())));
  }
}
