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
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.web.filter.OncePerRequestFilter;

class LoginOrTokenFilter extends OncePerRequestFilter {

  static final String ADMIN = "ADMIN";
  static final String COLLECT = "COLLECT";
  static final String READ = "READ";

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
    final Optional<String> role;
    if (token.isPresent()) {
      role = token.flatMap(this::findTokenRole);
    } else {
      role = findLoginRole(request);
    }
    if (token.isPresent() && role.isEmpty()) {
      response.setStatus(HttpStatus.UNAUTHORIZED.value());
      return;
    }
    role.ifPresent(LoginOrTokenFilter::authenticate);
    filterChain.doFilter(request, response);
  }

  private Optional<String> findTokenRole(final String token) {
    if (collectorsService.isCollectorToken(token)) {
      return Optional.of(COLLECT);
    }
    if (tokensService.use(token)) {
      return Optional.of(READ);
    }
    return Optional.empty();
  }

  private Optional<String> findLoginRole(final HttpServletRequest request) {
    return LoginSession.findSessionKey(request).filter(sessionService::isValid).map(key -> ADMIN);
  }

  private static Optional<String> findToken(final HttpServletRequest request) {
    return Optional.ofNullable(request.getHeader(HttpHeaders.AUTHORIZATION))
        .filter(header -> header.regionMatches(true, 0, BEARER, 0, BEARER.length()))
        .map(header -> header.substring(BEARER.length()).trim());
  }

  private static void authenticate(final String role) {
    SecurityContextHolder.setContext(
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                role, null, AuthorityUtils.createAuthorityList(ROLE_PREFIX + role))));
  }
}
