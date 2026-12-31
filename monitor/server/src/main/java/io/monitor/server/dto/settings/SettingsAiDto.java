package io.monitor.server.dto.settings;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;

public interface SettingsAiDto {

  int MAX_URL_LENGTH = 500;
  int MAX_MODEL_LENGTH = 200;
  int MAX_KEY_LENGTH = 1_000;
  String URL_PATTERN = "(https?://[^\\s\\p{C}?#]+)?";
  String MODEL_PATTERN = "[^\\p{Cc}\\p{Zl}\\p{Zp}]*";
  String KEY_PATTERN = "[\\x21-\\x7E]*";
  String UNNEEDED_URL_END = "(/chat/completions)?/*$";

  interface Get {

    // 키는 저장했는지만 알려준다
    record Res(String baseUrl, String model, boolean hasApiKey) {}
  }

  interface Put {

    // baseUrl이 비면 AI 분석을 끈다. apiKey가 null이면 저장한 키를 그대로 쓴다
    record Req(
        @NotNull @Size(max = MAX_URL_LENGTH) @Pattern(regexp = URL_PATTERN) String baseUrl,
        @NotNull @Size(max = MAX_MODEL_LENGTH) @Pattern(regexp = MODEL_PATTERN) String model,
        @Size(max = MAX_KEY_LENGTH) @Pattern(regexp = KEY_PATTERN) String apiKey) {

      public Req {
        if (baseUrl != null) {
          baseUrl = baseUrl.strip().replaceFirst(UNNEEDED_URL_END, "");
        }
        if (model != null) {
          model = model.strip();
        }
        if (apiKey != null) {
          apiKey = apiKey.strip();
          if (apiKey.isEmpty()) {
            apiKey = null;
          }
        }
      }

      @AssertTrue
      public boolean isModelPresent() {
        return baseUrl == null || baseUrl.isEmpty() || model != null && !model.isEmpty();
      }

      @AssertTrue
      public boolean isBaseUrlParsable() {
        if (baseUrl == null || baseUrl.isEmpty()) {
          return true;
        }
        try {
          return URI.create(baseUrl).getHost() != null;
        } catch (final IllegalArgumentException e) {
          return false;
        }
      }

      @Override
      public String toString() {
        return "SettingsAiDto.Put.Req[baseUrl=" + baseUrl + ", model=" + model + "]";
      }
    }
  }

  interface Post {

    interface Test {

      record Res(boolean success, String detail) {}
    }
  }
}
