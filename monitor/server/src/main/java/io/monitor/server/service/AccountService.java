package io.monitor.server.service;

import io.monitor.server.dto.AccountDto;
import io.monitor.server.entity.AccountEntity;
import io.monitor.server.repository.AccountQueryRepository;
import io.monitor.server.repository.AccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

  private final AccountRepository accountRepository;
  private final AccountQueryRepository accountQueryRepository;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  public AccountService(
      final AccountRepository accountRepository,
      final AccountQueryRepository accountQueryRepository,
      final PasswordEncoder passwordEncoder,
      final Clock clock) {
    this.accountRepository = accountRepository;
    this.accountQueryRepository = accountQueryRepository;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
  }

  public UUID create(final AccountDto.Post.Req req) {
    final AccountEntity account =
        AccountEntity.builder()
            .username(req.username())
            .passwordHash(passwordEncoder.encode(req.password()))
            .sessionKey(UUID.randomUUID())
            .passwordChangedAt(clock.instant())
            .build();
    try {
      return accountRepository.save(account).getSessionKey();
    } catch (final DataIntegrityViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, null, e);
    }
  }

  @Transactional
  public UUID changePassword(final AccountDto.Put.Password.Req req) {
    final UUID newSessionKey = UUID.randomUUID();
    final Instant changedAt = clock.instant();
    final boolean changed =
        accountQueryRepository
            .find()
            .filter(
                account ->
                    passwordEncoder.matches(req.currentPassword(), account.getPasswordHash()))
            .map(AccountEntity::getSessionKey)
            .filter(
                sessionKey ->
                    accountQueryRepository.updatePassword(
                        sessionKey,
                        passwordEncoder.encode(req.newPassword()),
                        newSessionKey,
                        changedAt))
            .isPresent();
    if (!changed) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    return newSessionKey;
  }
}
