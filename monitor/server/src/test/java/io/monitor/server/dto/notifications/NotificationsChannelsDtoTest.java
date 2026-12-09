package io.monitor.server.dto.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.entity.NotificationChannelEntity.Type;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NotificationsChannelsDtoTest {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();
  private static final String BOT_TOKEN = "123456:ABC-def_ghijklmnopqrstuv";
  private static final NotificationsChannelsDto.Post.Events EVENTS =
      new NotificationsChannelsDto.Post.Events(true, true, false, false);

  private static NotificationsChannelsDto.Post.Req req(
      final Type type, final String url, final String botToken, final String chatId) {
    return new NotificationsChannelsDto.Post.Req(
        type, "dev-alerts", url, botToken, chatId, "ko", true, EVENTS);
  }

  private static boolean isValid(final NotificationsChannelsDto.Post.Req req) {
    return VALIDATOR.validate(req).isEmpty();
  }

  private static boolean isValidWebhook(final Type type, final String url) {
    return isValid(req(type, url, null, null));
  }

  private static boolean isValidName(final String name) {
    final String url = "https://hooks.slack.com/services/a";
    return isValid(
        new NotificationsChannelsDto.Post.Req(
            Type.SLACK, name, url, null, null, "en", true, EVENTS));
  }

  private static boolean isValidTelegram(final String botToken, final String chatId) {
    return isValid(req(Type.TELEGRAM, null, botToken, chatId));
  }

  @ParameterizedTest
  @CsvSource({
    "SLACK,https://hooks.slack.com/services/T0/B0/abcd",
    "DISCORD,https://discord.com/api/webhooks/1/abcd",
    "DISCORD,https://discordapp.com/api/webhooks/1/abcd",
    "GOOGLE_CHAT,https://chat.googleapis.com/v1/spaces/A/messages?key=k&token=t"
  })
  void 종류별로_정해진_주소만_쓸_수_있다(final Type type, final String url) {
    assertTrue(isValidWebhook(type, url));
  }

  @ParameterizedTest
  @CsvSource({
    "SLACK,http://hooks.slack.com/services/a",
    "SLACK,https://hooks.slack.com.evil.com/a",
    "SLACK,https://discord.com/api/webhooks/1/abcd",
    "SLACK,https://HOOKS.slack.com/a",
    "DISCORD,https://discord.com/api/other/1",
    "DISCORD,https://hooks.slack.com/services/a",
    "GOOGLE_CHAT,https://chat.googleapis.com.evil.com/a",
    "GOOGLE_CHAT,http://localhost:8080/a",
    "SLACK,https://hooks.slack.com/a b",
    "SLACK,https://hooks.slack.com/a^b"
  })
  void 다른_주소는_쓸_수_없다(final Type type, final String url) {
    assertFalse(isValidWebhook(type, url));
  }

  @Test
  void 주소에_제어문자를_넣을_수_없고_500자까지다() {
    final String prefix = "https://hooks.slack.com/";
    assertFalse(isValidWebhook(Type.SLACK, prefix + "a\n"));
    assertTrue(isValidWebhook(Type.SLACK, prefix + "a".repeat(500 - prefix.length())));
    assertFalse(isValidWebhook(Type.SLACK, prefix + "a".repeat(501 - prefix.length())));
  }

  @Test
  void 웹훅은_주소_없이도_형식은_맞고_비밀값_여부는_따로_본다() {
    assertTrue(isValidWebhook(Type.SLACK, null));
    assertNull(req(Type.SLACK, "", null, null).url());
  }

  @Test
  void 웹훅은_텔레그램_값을_버린다() {
    final NotificationsChannelsDto.Post.Req req =
        req(Type.SLACK, "https://hooks.slack.com/a", BOT_TOKEN, "-100");
    assertNull(req.botToken());
    assertNull(req.chatId());
  }

  @Test
  void 텔레그램은_주소를_버린다() {
    final NotificationsChannelsDto.Post.Req req =
        req(Type.TELEGRAM, "http://localhost", BOT_TOKEN, "-100");
    assertNull(req.url());
    assertTrue(isValid(req));
  }

  @ParameterizedTest
  @CsvSource({
    "123456:ABC-def_ghijklmnopqrstuv,-1001234567890",
    "1:aaaaaaaaaaaaaaaaaaaa,42",
    "123456:ABC-def_ghijklmnopqrstuv,@my_channel"
  })
  void 올바른_텔레그램_값(final String botToken, final String chatId) {
    assertTrue(isValidTelegram(botToken, chatId));
  }

  @ParameterizedTest
  @CsvSource({
    "123456:short,-100",
    "abc:ABC-def_ghijklmnopqrstuv,-100",
    "123456:ABC-def_ghijklmnopqrst/v,-100",
    "123456:ABC-def_ghijklmnopqrstuv,abc",
    "123456:ABC-def_ghijklmnopqrstuv,@abc",
    "123456:ABC-def_ghijklmnopqrstuv,-1 2"
  })
  void 잘못된_텔레그램_값(final String botToken, final String chatId) {
    assertFalse(isValidTelegram(botToken, chatId));
  }

  @Test
  void 텔레그램은_chat_ID가_필수고_봇_토큰은_형식만_본다() {
    assertFalse(isValidTelegram(BOT_TOKEN, null));
    assertFalse(isValidTelegram(BOT_TOKEN, ""));
    assertTrue(isValidTelegram(null, "-100"));
    assertNull(req(Type.TELEGRAM, null, "", "-100").botToken());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "a\nb", "a\tb", "a b"})
  void 잘못된_이름(final String name) {
    assertFalse(isValidName(name));
  }

  @Test
  void 이름은_50자까지다() {
    assertTrue(isValidName("가".repeat(50)));
    assertFalse(isValidName("가".repeat(51)));
  }

  @Test
  void 언어와_종류와_상황은_필수다() {
    final String url = "https://hooks.slack.com/a";
    assertFalse(
        isValid(
            new NotificationsChannelsDto.Post.Req(
                Type.SLACK, "a", url, null, null, "ja", true, EVENTS)));
    assertFalse(
        isValid(
            new NotificationsChannelsDto.Post.Req(
                Type.SLACK, "a", url, null, null, null, true, EVENTS)));
    assertFalse(
        isValid(
            new NotificationsChannelsDto.Post.Req(null, "a", url, null, null, "en", true, EVENTS)));
    assertFalse(
        isValid(
            new NotificationsChannelsDto.Post.Req(
                Type.SLACK, "a", url, null, null, "en", null, EVENTS)));
    assertFalse(
        isValid(
            new NotificationsChannelsDto.Post.Req(
                Type.SLACK, "a", url, null, null, "en", true, null)));
  }

  @Test
  void 검사_실패에_비밀값이_남지_않는다() {
    final String secret = "https://hooks.slack.com/SECRET " + BOT_TOKEN;
    VALIDATOR
        .validate(req(Type.SLACK, secret, null, null))
        .forEach(violation -> assertEquals(false, violation.getInvalidValue()));
    VALIDATOR
        .validate(req(Type.TELEGRAM, null, "SECRET", "-100"))
        .forEach(violation -> assertEquals(false, violation.getInvalidValue()));
    assertFalse(req(Type.TELEGRAM, null, BOT_TOKEN, "-100").toString().contains(BOT_TOKEN));
  }

  @Test
  void 수정_요청은_채널_검사를_그대로_쓴다() {
    final NotificationsChannelsDto.Put.Req req =
        new NotificationsChannelsDto.Put.Req(req(Type.SLACK, "http://evil", null, null));
    assertEquals(1, VALIDATOR.validate(req).size());
  }
}
