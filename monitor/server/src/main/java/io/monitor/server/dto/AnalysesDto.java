package io.monitor.server.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DateTimeException;
import java.time.ZoneId;

public interface AnalysesDto {

  int MAX_QUESTION_LENGTH = 2_000;
  int MAX_HOURS = 168;
  String LANGUAGE_PATTERN = "en|ko";

  interface Get {

    record Req(Long issueId, int limit) {}
  }

  interface Post {

    record Req(
        Long issueId,
        @Size(max = MAX_QUESTION_LENGTH) String question,
        @NotNull @Min(1) @Max(MAX_HOURS) Integer hours,
        @NotNull @Pattern(regexp = LANGUAGE_PATTERN) String language,
        @NotNull String timeZone) {

      public Req {
        if (question != null) {
          question = question.replace("\0", "").strip();
          if (question.isEmpty()) {
            question = null;
          }
        }
      }

      @AssertTrue
      public boolean isTimeZoneValid() {
        if (timeZone == null) {
          return true;
        }
        try {
          ZoneId.of(timeZone);
          return true;
        } catch (final DateTimeException e) {
          return false;
        }
      }
    }

    record Res(long id) {}
  }
}
