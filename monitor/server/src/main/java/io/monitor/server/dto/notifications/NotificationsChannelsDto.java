package io.monitor.server.dto.notifications;

import com.fasterxml.jackson.annotation.JsonCreator;
import io.monitor.server.entity.NotificationChannelEntity.Type;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;

public interface NotificationsChannelsDto {

  int MAX_NAME_LENGTH = 50;
  int MAX_URL_LENGTH = 500;
  String NO_CONTROL_PATTERN = "[^\\p{Cc}\\p{Zl}\\p{Zp}]*";
  String URL_PATTERN = "[^\\s\\p{C}]*";
  String LANGUAGE_PATTERN = "en|ko";
  String BOT_TOKEN_PATTERN = "\\d{1,20}:[A-Za-z0-9_-]{20,100}";
  String CHAT_ID_PATTERN = "-?\\d{1,20}|@[A-Za-z0-9_]{5,32}";
  List<String> SLACK_URLS = List.of("https://hooks.slack.com/");
  List<String> DISCORD_URLS =
      List.of("https://discord.com/api/webhooks/", "https://discordapp.com/api/webhooks/");
  List<String> GOOGLE_CHAT_URLS = List.of("https://chat.googleapis.com/");

  interface Post {

    record Req(
        @NotNull Type type,
        @NotBlank @Size(max = MAX_NAME_LENGTH) @Pattern(regexp = NO_CONTROL_PATTERN) String name,
        String url,
        String botToken,
        @Pattern(regexp = CHAT_ID_PATTERN) String chatId,
        @NotNull @Pattern(regexp = LANGUAGE_PATTERN) String language,
        @NotNull Boolean enabled,
        @NotNull @Valid Events events) {

      public Req {
        url = emptyToNull(url);
        botToken = emptyToNull(botToken);
        chatId = emptyToNull(chatId);
        if (type == Type.TELEGRAM) {
          url = null;
        } else {
          botToken = null;
          chatId = null;
        }
      }

      @AssertTrue
      public boolean isUrlAllowed() {
        return url == null
            || url.length() <= MAX_URL_LENGTH
                && url.matches(URL_PATTERN)
                && (type == null || isAllowedUrl(type, url));
      }

      @AssertTrue
      public boolean isBotTokenValid() {
        return botToken == null || botToken.matches(BOT_TOKEN_PATTERN);
      }

      @AssertTrue
      public boolean isChatIdPresent() {
        return type != Type.TELEGRAM || chatId != null;
      }

      @Override
      public String toString() {
        return "NotificationsChannelsDto.Post.Req[type=" + type + ", name=" + name + "]";
      }
    }

    record Events(boolean newIssue, boolean reopenedIssue, boolean collector, boolean app) {}

    record Res(long id) {}

    interface Test {

      record Res(boolean success, String detail) {}
    }

    private static String emptyToNull(final String value) {
      if (value == null || value.isEmpty()) {
        return null;
      }
      return value;
    }

    private static boolean isAllowedUrl(final Type type, final String url) {
      return allowedPrefixes(type).stream().anyMatch(url::startsWith) && isParsable(url);
    }

    private static List<String> allowedPrefixes(final Type type) {
      return switch (type) {
        case SLACK -> SLACK_URLS;
        case DISCORD -> DISCORD_URLS;
        case GOOGLE_CHAT -> GOOGLE_CHAT_URLS;
        case TELEGRAM -> List.of();
      };
    }

    private static boolean isParsable(final String url) {
      try {
        URI.create(url);
        return true;
      } catch (final IllegalArgumentException e) {
        return false;
      }
    }
  }

  interface Put {

    record Req(@NotNull @Valid Post.Req channel) {

      @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
      public Req {}
    }
  }
}
