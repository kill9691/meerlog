package io.monitor.server.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

@Component
public class LoginSession {

  private static final String SESSION_KEY = "sessionKey";

  private final CsrfTokenRepository csrfTokenRepository;

  public LoginSession(final CsrfTokenRepository csrfTokenRepository) {
    this.csrfTokenRepository = csrfTokenRepository;
  }

  public static boolean isLoggedIn() {
    // 만료 상태도 로그인으로 본다. 비밀번호를 바꿔야 다시 ADMIN이 된다.
    return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
        .map(Authentication::getName)
        .filter(
            name ->
                LoginOrTokenFilter.ADMIN.equals(name)
                    || LoginOrTokenFilter.PASSWORD_EXPIRED.equals(name))
        .isPresent();
  }

  public void start(
      final UUID sessionKey, final HttpServletRequest request, final HttpServletResponse response) {
    request.getSession().setAttribute(SESSION_KEY, sessionKey);
    request.changeSessionId();
    renewCsrfToken(request, response);
  }

  public void end(final HttpServletRequest request, final HttpServletResponse response) {
    request.getSession().invalidate();
    renewCsrfToken(request, response);
  }

  public void sendCsrfToken(final HttpServletRequest request, final HttpServletResponse response) {
    final CsrfToken token =
        Optional.ofNullable(csrfTokenRepository.loadToken(request))
            .orElseGet(() -> csrfTokenRepository.generateToken(request));
    csrfTokenRepository.saveToken(token, request, response);
  }

  static Optional<UUID> findSessionKey(final HttpServletRequest request) {
    return Optional.ofNullable(request.getSession(false))
        .map(session -> (UUID) session.getAttribute(SESSION_KEY));
  }

  private void renewCsrfToken(
      final HttpServletRequest request, final HttpServletResponse response) {
    csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
  }
}
