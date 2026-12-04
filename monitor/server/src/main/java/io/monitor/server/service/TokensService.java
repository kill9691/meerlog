package io.monitor.server.service;

import io.monitor.server.dto.TokensDto;
import io.monitor.server.entity.TokenEntity;
import io.monitor.server.entity.TokenKind;
import io.monitor.server.repository.TokenQueryRepository;
import io.monitor.server.repository.TokenRepository;
import io.monitor.server.vo.TokensVo;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TokensService {

  private static final int TOKEN_BYTES = 32;
  private static final Duration LAST_USED_INTERVAL = Duration.ofMinutes(1);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final TokenRepository tokenRepository;
  private final TokenQueryRepository tokenQueryRepository;

  public TokensService(
      final TokenRepository tokenRepository, final TokenQueryRepository tokenQueryRepository) {
    this.tokenRepository = tokenRepository;
    this.tokenQueryRepository = tokenQueryRepository;
  }

  public List<TokensVo.Get.Token> findRecent() {
    return tokenQueryRepository.findRecent().stream().map(TokensVo.Get.Token::from).toList();
  }

  public TokensDto.Post.Res create(final TokensDto.Post.Req req) {
    final String token = randomToken();
    final TokenEntity entity =
        TokenEntity.builder()
            .name(req.name())
            .kind(req.kind())
            .hash(sha256(token))
            .createdAt(now())
            .build();
    return TokensDto.Post.Res.from(tokenRepository.save(entity), token);
  }

  @Transactional
  public void delete(final long id) {
    if (!tokenQueryRepository.delete(id)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
  }

  @Transactional
  public Optional<TokenKind> use(final String token) {
    final Optional<TokenEntity> entity = tokenQueryRepository.findByHash(sha256(token));
    entity.filter(TokensService::needsUseRecord).ifPresent(this::recordUse);
    return entity.map(TokenEntity::getKind);
  }

  private void recordUse(final TokenEntity token) {
    tokenQueryRepository.updateLastUsedAt(token.getId(), now());
  }

  private static boolean needsUseRecord(final TokenEntity token) {
    return token.getLastUsedAt() == null
        || token.getLastUsedAt().isBefore(now().minus(LAST_USED_INTERVAL));
  }

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MILLIS);
  }

  private static String randomToken() {
    final byte[] bytes = new byte[TOKEN_BYTES];
    RANDOM.nextBytes(bytes);
    return HexFormat.of().formatHex(bytes);
  }

  private static String sha256(final String text) {
    try {
      final MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (final NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
