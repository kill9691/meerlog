package io.monitor.server.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import io.monitor.server.logformat.InvalidLogFormatException;
import io.monitor.server.logformat.LogFormatSyntax;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

public interface CollectorsDto {

  int MAX_NAME_LENGTH = 100;
  int MAX_TEXT_LENGTH = 500;
  int MAX_APPS = 50;
  String NAME_PATTERN = "[\\p{L}\\p{Nd}]([\\p{L}\\p{Nd}._-]*[\\p{L}\\p{Nd}_-])?";
  String NOT_WINDOWS_RESERVED = "(?!(?i:con|prn|aux|nul|com[1-9]|lpt[1-9])(\\.|$))";
  String APP_NAME_PATTERN = NOT_WINDOWS_RESERVED + NAME_PATTERN;
  String SERVER_URL_PATTERN = "(?i)https?://([\\w.-]+|\\[[\\da-f:]+\\])(:\\d+)?(/[\\w.~/-]*)?";
  String LOG_DIR_PATTERN =
      "(/|[A-Za-z]:[/\\\\])[^\\p{C}\\p{Zl}\\p{Zp}'\"\\u2018-\\u201F`$%,;&|<>!]*";

  interface Post {

    record Req(
        @NotNull @Size(max = MAX_NAME_LENGTH) @Pattern(regexp = NAME_PATTERN) String name,
        @NotNull @Size(max = MAX_TEXT_LENGTH) @Pattern(regexp = SERVER_URL_PATTERN)
            String serverUrl,
        @NotNull String logCharset,
        @NotNull String timeZone,
        @NotNull @Size(min = 1, max = MAX_APPS) List<@NotNull @Valid App> apps) {

      @AssertTrue
      public boolean isLogCharsetSupported() {
        try {
          return logCharset == null || Charset.isSupported(logCharset);
        } catch (final IllegalCharsetNameException e) {
          return false;
        }
      }

      @AssertTrue
      public boolean isTimeZoneSupported() {
        return timeZone == null || ZoneId.getAvailableZoneIds().contains(timeZone);
      }

      @AssertTrue
      public boolean isAppNamesUnique() {
        return apps == null || countDistinctAppNames(apps) == countAppNames(apps);
      }
    }

    record App(
        @NotNull @Size(max = MAX_NAME_LENGTH) @Pattern(regexp = APP_NAME_PATTERN) String name,
        @NotNull @Size(max = MAX_TEXT_LENGTH) @Pattern(regexp = LOG_DIR_PATTERN) String logDir,
        @Size(max = MAX_TEXT_LENGTH) @Pattern(regexp = SERVER_URL_PATTERN) String healthUrl,
        String logFormat) {

      public App {
        if (healthUrl != null && healthUrl.isEmpty()) {
          healthUrl = null;
        }
        if (logFormat != null) {
          logFormat = logFormat.strip();
        }
        if (logFormat != null && logFormat.isEmpty()) {
          logFormat = null;
        }
      }

      @AssertTrue
      public boolean isLogFormatValid() {
        if (logFormat == null) {
          return true;
        }
        try {
          LogFormatSyntax.compile(logFormat);
          return true;
        } catch (final InvalidLogFormatException e) {
          return false;
        }
      }
    }

    private static long countAppNames(final List<App> apps) {
      return apps.stream().filter(Post::hasName).count();
    }

    private static long countDistinctAppNames(final List<App> apps) {
      return apps.stream()
          .filter(Post::hasName)
          .map(app -> app.name().toLowerCase(Locale.ROOT))
          .distinct()
          .count();
    }

    private static boolean hasName(final App app) {
      return app != null && app.name() != null;
    }
  }

  interface Put {

    record Req(@NotNull @Valid Post.Req collector) {

      @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
      public Req {}
    }
  }
}
