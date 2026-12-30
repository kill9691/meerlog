package io.monitor.server.service;

import io.monitor.server.PasswordProperties;
import io.monitor.server.dto.SessionDto;
import io.monitor.server.entity.AccountEntity;
import io.monitor.server.repository.AccountQueryRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionService {

  public enum SessionStatus {
    ACTIVE,
    EXPIRED
  }

  private final AccountQueryRepository accountQueryRepository;
  private final PasswordEncoder passwordEncoder;
  private final PasswordProperties passwordProperties;
  private final Clock clock;

  public SessionService(
      final AccountQueryRepository accountQueryRepository,
      final PasswordEncoder passwordEncoder,
      final PasswordProperties passwordProperties,
      final Clock clock) {
    this.accountQueryRepository = accountQueryRepository;
    this.passwordEncoder = passwordEncoder;
    this.passwordProperties = passwordProperties;
    this.clock = clock;
  }

  public SessionDto.Get.Res find(final boolean loggedIn) {
    final Optional<AccountEntity> account = accountQueryRepository.find();
    final boolean passwordExpired = loggedIn && account.map(this::isExpired).orElse(false);
    return new SessionDto.Get.Res(account.isPresent(), loggedIn, passwordExpired);
  }

  // 세션키가 유효하면 상태(만료 여부)를, 아니면 비어 있음을 돌려준다.
  public Optional<SessionStatus> statusOf(final UUID sessionKey) {
    return accountQueryRepository
        .find()
        .filter(account -> sessionKey.equals(account.getSessionKey()))
        .map(account -> isExpired(account) ? SessionStatus.EXPIRED : SessionStatus.ACTIVE);
  }

  public UUID login(final SessionDto.Post.Req req) {
    return accountQueryRepository
        .find()
        .filter(account -> passwordEncoder.matches(req.password(), account.getPasswordHash()))
        .filter(account -> account.getUsername().equals(req.username()))
        .map(AccountEntity::getSessionKey)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  }

  private boolean isExpired(final AccountEntity account) {
    return account
        .getPasswordChangedAt()
        .plus(Duration.ofDays(passwordProperties.maxAgeDays()))
        .isBefore(clock.instant());
  }
}
