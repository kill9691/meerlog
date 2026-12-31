package io.monitor.server.security;

import io.monitor.server.service.CollectorsService;
import io.monitor.server.service.SessionService;
import io.monitor.server.service.TokensService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {

  private static final String SESSION = "/session";
  private static final String ACCOUNT = "/account";
  private static final String ACCOUNT_PASSWORD = "/account/password";
  private static final String LOGS = "/logs";
  private static final String MCP = "/mcp";
  private static final String COLLECTORS_HEARTBEAT = "/collectors/heartbeat";
  private static final String COLLECTORS_STATUS = "/collectors/status";
  private static final String[] READABLE = {"/logs/**", "/issues/**"};
  private static final Set<String> LOGIN_PATHS = Set.of(SESSION, ACCOUNT);
  private static final String CSRF_COOKIE = "MONITOR_XSRF";
  private static final String SAME_SITE = "Strict";

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  CsrfTokenRepository csrfTokenRepository() {
    final CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
    repository.setCookieName(CSRF_COOKIE);
    repository.setCookieCustomizer(cookie -> cookie.sameSite(SAME_SITE));
    return repository;
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      final HttpSecurity http,
      final CsrfTokenRepository csrfTokenRepository,
      final SessionService sessionService,
      final TokensService tokensService,
      final CollectorsService collectorsService)
      throws Exception {
    return http.addFilterBefore(
            new LoginOrTokenFilter(sessionService, tokensService, collectorsService),
            CsrfFilter.class)
        .requestCache(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .csrf(
            csrf ->
                csrf.csrfTokenRepository(csrfTokenRepository)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                    .requireCsrfProtectionMatcher(SecurityConfig::needsCsrfToken))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
        .authorizeHttpRequests(
            requests ->
                requests
                    .dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, SESSION)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, SESSION, ACCOUNT)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, LOGS, COLLECTORS_HEARTBEAT)
                    .hasRole(LoginOrTokenFilter.COLLECT)
                    .requestMatchers(HttpMethod.GET, COLLECTORS_STATUS)
                    .hasAnyRole(LoginOrTokenFilter.ADMIN, LoginOrTokenFilter.READ)
                    .requestMatchers(MCP)
                    .hasRole(LoginOrTokenFilter.READ)
                    .requestMatchers(HttpMethod.GET, READABLE)
                    .hasAnyRole(LoginOrTokenFilter.ADMIN, LoginOrTokenFilter.READ)
                    // 비밀번호가 만료되면 변경과 로그아웃만 허용한다
                    .requestMatchers(HttpMethod.PUT, ACCOUNT_PASSWORD)
                    .hasAnyRole(LoginOrTokenFilter.ADMIN, LoginOrTokenFilter.PASSWORD_EXPIRED)
                    .requestMatchers(HttpMethod.DELETE, SESSION)
                    .hasAnyRole(LoginOrTokenFilter.ADMIN, LoginOrTokenFilter.PASSWORD_EXPIRED)
                    .anyRequest()
                    .hasRole(LoginOrTokenFilter.ADMIN))
        .build();
  }

  private static boolean needsCsrfToken(final HttpServletRequest request) {
    return CsrfFilter.DEFAULT_CSRF_MATCHER.matches(request)
        && (LoginSession.isLoggedIn() || isLogin(request));
  }

  private static boolean isLogin(final HttpServletRequest request) {
    return HttpMethod.POST.matches(request.getMethod())
        && LOGIN_PATHS.contains(request.getServletPath());
  }
}
