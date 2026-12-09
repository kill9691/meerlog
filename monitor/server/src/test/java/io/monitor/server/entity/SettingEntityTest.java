package io.monitor.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SettingEntityTest {

  private static final String URL = "https://meerlog.example.com";

  private static SettingEntity saved() {
    final SettingEntity setting = SettingEntity.empty();
    setting.update(30, URL);
    return setting;
  }

  @Test
  void 빠진_값은_유지한다() {
    final SettingEntity setting = saved();
    setting.update(null, null);
    assertEquals(30, setting.getLogRetentionDays());
    assertEquals(URL, setting.getPublicUrl());
  }

  @Test
  void 보관_기간만_바꾼다() {
    final SettingEntity setting = saved();
    setting.update(7, null);
    assertEquals(7, setting.getLogRetentionDays());
    assertEquals(URL, setting.getPublicUrl());
  }

  @Test
  void 빈_주소는_지운다() {
    final SettingEntity setting = saved();
    setting.update(null, "");
    assertEquals(30, setting.getLogRetentionDays());
    assertNull(setting.getPublicUrl());
  }

  @Test
  void 처음_주소만_저장하면_보관_기간은_비워_둔다() {
    final SettingEntity setting = SettingEntity.empty();
    setting.update(null, URL);
    assertNull(setting.getLogRetentionDays());
    assertEquals(URL, setting.getPublicUrl());
  }
}
