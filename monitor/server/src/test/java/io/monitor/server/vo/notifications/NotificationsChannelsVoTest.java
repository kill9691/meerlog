package io.monitor.server.vo.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.entity.NotificationChannelEntity.Type;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class NotificationsChannelsVoTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String SLACK_URL = "https://hooks.slack.com/services/T0/B0/SECRETabcd";
  private static final String BOT_TOKEN = "123456:SECRETdef_ghijklmnopqrstuv";

  @Test
  void 웹훅은_호스트와_끝_4자만_보여준다() {
    final NotificationChannelEntity channel =
        NotificationChannelEntity.builder()
            .id(1L)
            .type(Type.SLACK)
            .name("dev-alerts")
            .url(SLACK_URL)
            .language("ko")
            .enabled(true)
            .newIssue(true)
            .reopenedIssue(true)
            .build();
    final NotificationsChannelsVo.Get.Channel vo =
        NotificationsChannelsVo.Get.Channel.from(channel);
    assertEquals("hooks.slack.com/…/abcd", vo.target());
    final String json = JSON.writeValueAsString(vo);
    assertFalse(json.contains("SECRET"));
    assertFalse(json.contains("url"));
    assertTrue(
        json.contains(
            "\"events\":{\"newIssue\":true,\"reopenedIssue\":true,\"collector\":false,"
                + "\"app\":false}"));
  }

  @Test
  void 텔레그램은_chat_ID만_보여준다() {
    final NotificationChannelEntity channel =
        NotificationChannelEntity.builder()
            .id(2L)
            .type(Type.TELEGRAM)
            .name("on-call")
            .botToken(BOT_TOKEN)
            .chatId("-1001234567890")
            .language("en")
            .build();
    final NotificationsChannelsVo.Get.Channel vo =
        NotificationsChannelsVo.Get.Channel.from(channel);
    assertEquals("chat -1001234567890", vo.target());
    final String json = JSON.writeValueAsString(vo);
    assertFalse(json.contains("SECRET"));
    assertFalse(json.contains("botToken"));
  }
}
