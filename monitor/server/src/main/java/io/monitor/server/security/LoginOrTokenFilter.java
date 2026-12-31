package io.monitor.server.security;

import io.monitor.server.service.CollectorsService;
import io.monitor.server.service.SessionService;
import io.monitor.server.service.TokensService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.web.filter.OncePerRequestFilter;

class LoginOrTokenFilter extends OncePerRequestFilter {

  static final String ADMIN = "ADMIN";
  static final String COLLECT = "COLLECT";
  static final String READ = "READ";
  // 로그인했지만 비밀번호가 만료된 상태. 비밀번호 변경과 로그아웃만 허용한다.
  static final String PASSWORD_EXPIRED = "PASSWORD_EXPIRED";

  private static final String BEARER = "Bearer ";
  private static final String ROLE_PREFIX = "ROLE_";

  private final SessionService sessionService;
  private final TokensService tokensService;
  private final CollectorsService collectorsService;

  LoginOrTokenFilter(
      final SessionService sessionService,
      final TokensService tokensService,
      final CollectorsService collectorsService) {
    this.sessionService = sessionService;
    this.tokensService = tokensService;
    this.collectorsService = collectorsService;
  }

  @Override
  protected void doFilterInternal(
      final HttpServletRequest request,
      final HttpServletResponse response,
      final FilterChain filterChain)
      throws ServletException, IOException {
    final Optional<String> token = findToken(request);
    final Optional<Authentication> authentication;
    if (token.isPresent()) {
      authentication = token.flatMap(this::findTokenAuthentication);
    } else {
      authentication = findLoginAuthentication(request);
    }
    if (token.isPresent() && authentication.isEmpty()) {
      response.setStatus(HttpStatus.UNAUTHORIZED.value());
      return;
    }
    authentication.ifPresent(LoginOrTokenFilter::authenticate);
    filterChain.doFilter(request, response);
  }

  private Optional<Authentication> findTokenAuthentication(final String token) {
    final Optional<Long> collectorId = collectorsService.findIdByToken(token);
    if (collectorId.isPresent()) {
      return collectorId.map(id -> authentication(new CollectorPrincipal(id), COLLECT));
    }
    if (tokensService.use(token)) {
      return Optional.of(authentication(READ, READ));
    }
    return Optional.empty();
  }

  private Optional<Authentication> findLoginAuthentication(final HttpServletRequest request) {
    return LoginSession.findSessionKey(request)
        .flatMap(sessionService::statusOf)
        .map(LoginOrTokenFilter::roleFor)
        .map(role -> authentication(role, role));
  }

  private static String roleFor(final SessionService.SessionStatus status) {
    return status == SessionService.SessionStatus.EXPIRED ? PASSWORD_EXPIRED : ADMIN;
  }

  private static Optional<String> findToken(final HttpServletRequest request) {
    return Optional.ofNullable(request.getHeader(HttpHeaders.AUTHORIZATION))
        .filter(header -> header.regionMatches(true, 0, BEARER, 0, BEARER.length()))
        .map(header -> header.substring(BEARER.length()).trim());
  }

  private static Authentication authentication(final Object principal, final String role) {
    return UsernamePasswordAuthenticationToken.authenticated(
        principal, null, AuthorityUtils.createAuthorityList(ROLE_PREFIX + role));
  }

  private static void authenticate(final Authentication authentication) {
    SecurityContextHolder.setContext(new SecurityContextImpl(authentication));
  }
}
