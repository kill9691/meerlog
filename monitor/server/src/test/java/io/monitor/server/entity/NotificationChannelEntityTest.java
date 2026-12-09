package io.monitor.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.entity.NotificationChannelEntity.Type;
import org.junit.jupiter.api.Test;

class NotificationChannelEntityTest {

  private static final String SLACK_URL = "https://hooks.slack.com/services/old";
  private static final String BOT_TOKEN = "1:aaaaaaaaaaaaaaaaaaaa";

  private static NotificationChannelEntity slack(final String url) {
    return NotificationChannelEntity.builder()
        .type(Type.SLACK)
        .name("dev")
        .url(url)
        .language("ko")
        .enabled(true)
        .newIssue(true)
        .build();
  }

  private static NotificationChannelEntity telegram(final String botToken) {
    return NotificationChannelEntity.builder()
        .type(Type.TELEGRAM)
        .name("on-call")
        .botToken(botToken)
        .chatId("-100")
        .language("en")
        .enabled(false)
        .collector(true)
        .build();
  }

  @Test
  void 비밀값을_비우면_기존_값을_유지한다() {
    final NotificationChannelEntity channel = slack(SLACK_URL);
    final NotificationChannelEntity changed =
        NotificationChannelEntity.builder()
            .type(Type.SLACK)
            .name("renamed")
            .language("en")
            .enabled(false)
            .app(true)
            .build();
    assertTrue(channel.canUpdate(changed));
    channel.update(changed);
    assertEquals(SLACK_URL, channel.getUrl());
    assertEquals("renamed", channel.getName());
    assertEquals("en", channel.getLanguage());
    assertFalse(channel.isEnabled());
    assertFalse(channel.isNewIssue());
    assertTrue(channel.isApp());
  }

  @Test
  void 비밀값을_넣으면_바꾼다() {
    final NotificationChannelEntity channel = slack(SLACK_URL);
    channel.update(slack("https://hooks.slack.com/services/new"));
    assertEquals("https://hooks.slack.com/services/new", channel.getUrl());
  }

  @Test
  void 종류를_바꾸면_비밀값이_필수다() {
    final NotificationChannelEntity channel = slack(SLACK_URL);
    assertFalse(channel.canUpdate(telegram(null)));
    assertTrue(channel.canUpdate(telegram(BOT_TOKEN)));
    channel.update(telegram(BOT_TOKEN));
    assertEquals(Type.TELEGRAM, channel.getType());
    assertEquals(BOT_TOKEN, channel.getBotToken());
    assertNull(channel.getUrl());
    assertEquals("-100", channel.getChatId());
  }

  @Test
  void 텔레그램은_봇_토큰이_비밀값이다() {
    assertTrue(telegram(BOT_TOKEN).hasSecret());
    assertFalse(telegram(null).hasSecret());
    assertTrue(slack(SLACK_URL).hasSecret());
    assertFalse(slack(null).hasSecret());
  }
}
