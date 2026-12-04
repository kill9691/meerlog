package io.monitor.server.service;

import io.monitor.server.dto.SessionDto;
import io.monitor.server.entity.AccountEntity;
import io.monitor.server.repository.AccountQueryRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionService {

  private final AccountQueryRepository accountQueryRepository;
  private final PasswordEncoder passwordEncoder;

  public SessionService(
      final AccountQueryRepository accountQueryRepository, final PasswordEncoder passwordEncoder) {
    this.accountQueryRepository = accountQueryRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public SessionDto.Get.Res find(final boolean loggedIn) {
    return new SessionDto.Get.Res(accountQueryRepository.find().isPresent(), loggedIn);
  }

  public boolean isValid(final UUID sessionKey) {
    return accountQueryRepository
        .find()
        .map(AccountEntity::getSessionKey)
        .filter(sessionKey::equals)
        .isPresent();
  }

  public UUID login(final SessionDto.Post.Req req) {
    return accountQueryRepository
        .find()
        .filter(account -> passwordEncoder.matches(req.password(), account.getPasswordHash()))
        .filter(account -> account.getUsername().equals(req.username()))
        .map(AccountEntity::getSessionKey)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  }
}
