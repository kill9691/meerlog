package io.monitor.server.dto;

import io.monitor.server.entity.TokenEntity;
import io.monitor.server.entity.TokenKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public interface TokensDto {

  int MAX_NAME_LENGTH = 100;
  String NO_CONTROL_CHARS = "\\P{C}*";

  interface Post {

    record Req(
        @NotBlank @Size(max = MAX_NAME_LENGTH) @Pattern(regexp = NO_CONTROL_CHARS) String name,
        @NotNull TokenKind kind) {}

    record Res(
        long id, String name, TokenKind kind, Instant createdAt, Instant lastUsedAt, String token) {

      public static Res from(final TokenEntity entity, final String token) {
        return new Res(
            entity.getId(),
            entity.getName(),
            entity.getKind(),
            entity.getCreatedAt(),
            entity.getLastUsedAt(),
            token);
      }

      @Override
      public String toString() {
        return "TokensDto.Post.Res";
      }
    }
  }
}
