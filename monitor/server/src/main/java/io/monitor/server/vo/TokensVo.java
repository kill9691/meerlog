package io.monitor.server.vo;

import io.monitor.server.entity.TokenEntity;
import io.monitor.server.entity.TokenKind;
import java.time.Instant;

public interface TokensVo {

  interface Get {

    record Token(long id, String name, TokenKind kind, Instant createdAt, Instant lastUsedAt) {

      public static Token from(final TokenEntity entity) {
        return new Token(
            entity.getId(),
            entity.getName(),
            entity.getKind(),
            entity.getCreatedAt(),
            entity.getLastUsedAt());
      }
    }
  }
}
