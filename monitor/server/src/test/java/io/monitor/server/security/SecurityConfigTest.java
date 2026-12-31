package io.monitor.server.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.controller.CollectorsController;
import io.monitor.server.controller.LogsController;
import io.monitor.server.controller.collectors.CollectorsHeartbeatController;
import io.monitor.server.controller.collectors.CollectorsStatusController;
import io.monitor.server.controller.collectors.logformat.CollectorsLogFormatTestController;
import io.monitor.server.controller.dashboard.DashboardSummaryController;
import io.monitor.server.controller.issues.IssuesTrendingController;
import io.monitor.server.controller.notifications.NotificationsChannelsController;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.dto.collectors.CollectorsHeartbeatDto;
import io.monitor.server.dto.dashboard.DashboardSummaryDto;
import io.monitor.server.dto.issues.IssuesTrendingDto;
import io.monitor.server.dto.notifications.NotificationsChannelsDto;
import io.monitor.server.service.CollectorsService;
import io.monitor.server.service.LogsService;
import io.monitor.server.service.SessionService;
import io.monitor.server.service.TokensService;
import io.monitor.server.service.collectors.CollectorsHeartbeatService;
import io.monitor.server.service.collectors.CollectorsStatusService;
import io.monitor.server.service.collectors.logformat.CollectorsLogFormatTestService;
import io.monitor.server.service.dashboard.DashboardSummaryService;
import io.monitor.server.service.issues.IssuesTrendingService;
import io.monitor.server.service.notifications.NotificationsChannelsService;
import io.monitor.server.vo.collectors.CollectorsStatusVo;
import io.monitor.server.vo.issues.IssuesTrendingVo;
import io.monitor.server.vo.notifications.NotificationsChannelsVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class SecurityConfigTest {

  private static final HttpClient CLIENT = HttpClient.newHttpClient();
  private static final String LOGS = "{\"host\":\"PC1\",\"app\":\"order\",\"logs\":[]}";
  private static final String HEARTBEAT = "/collectors/heartbeat";
  private static final String HEARTBEAT_BODY =
      "{\"host\":\"node-1\",\"apps\":[{\"name\":\"order\",\"logStatus\":\"OK\","
          + "\"lastLogAt\":\"2026-12-08T08:00:00Z\",\"health\":\"UP\"}]}";
  private static final String TEST_LOGIN = "/session";
  private static final String SUMMARY = "/dashboard/summary?since=2026-12-10T00:00:00Z";
  private static final String CSRF_COOKIE = "MONITOR_XSRF";
  private static final long COLLECTOR_ID = 7L;
  private static final AtomicLong HEARTBEAT_COLLECTOR_ID = new AtomicLong();
  private static final AtomicReference<SessionService.SessionStatus> SESSION_STATUS =
      new AtomicReference<>(SessionService.SessionStatus.ACTIVE);

  private static ConfigurableApplicationContext context;

  @BeforeAll
  static void start() {
    context = new SpringApplicationBuilder(TestServer.class).run("--server.port=0");
  }

  @AfterAll
  static void stop() {
    context.close();
  }

  private static URI uri(final String path) {
    final String port = context.getEnvironment().getProperty("local.server.port");
    return URI.create("http://localhost:" + port + path);
  }

  private static String bodyFor(final String path) {
    if (HEARTBEAT.equals(path)) {
      return HEARTBEAT_BODY;
    }
    return LOGS;
  }

  @ParameterizedTest
  @CsvSource({
    "POST,/logs,COLLECT,204",
    "POST,/logs,READ,403",
    "POST,/logs,wrong,401",
    "POST,/logs,,401",
    "GET,/logs,COLLECT,403",
    "GET,/collectors,COLLECT,403",
    "GET,/collectors/1,COLLECT,403",
    "GET,/collectors/1,READ,403",
    "GET,/collectors/1,,401",
    "POST,/collectors/heartbeat,COLLECT,200",
    "POST,/collectors/heartbeat,READ,403",
    "POST,/collectors/heartbeat,wrong,401",
    "POST,/collectors/heartbeat,,401",
    "GET,/collectors/status,READ,200",
    "GET,/collectors/status,COLLECT,403",
    "GET,/collectors/status,wrong,401",
    "GET,/collectors/status,,401",
    "GET,/notifications/channels,READ,403",
    "GET,/notifications/channels,COLLECT,403",
    "GET,/notifications/channels,wrong,401",
    "GET,/notifications/channels,,401",
    "POST,/notifications/channels/1/test,READ,403",
    "POST,/notifications/channels/1/test,,401",
    "POST,/collectors/log-format/test,READ,403",
    "POST,/collectors/log-format/test,COLLECT,403",
    "POST,/collectors/log-format/test,wrong,401",
    "POST,/collectors/log-format/test,,401",
    "GET,/dashboard/summary?since=2026-12-10T00:00:00Z,READ,403",
    "GET,/dashboard/summary?since=2026-12-10T00:00:00Z,COLLECT,403",
    "GET,/dashboard/summary?since=2026-12-10T00:00:00Z,,401",
    "GET,/issues/trending,READ,200",
    "GET,/issues/trending,COLLECT,403",
    "GET,/issues/trending,,401",
    "GET,/analyses,READ,403",
    "GET,/analyses,,401",
    "POST,/analyses,READ,403",
    "POST,/analyses,COLLECT,403",
    "GET,/settings/ai,READ,403",
    "PUT,/settings/ai,READ,403",
    "POST,/settings/ai/test,,401"
  })
  void 토큰마다_정해진_경로만_쓸_수_있다(
      final String method, final String path, final String token, final int status)
      throws Exception {
    final HttpRequest.Builder request =
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .method(method, HttpRequest.BodyPublishers.ofString(bodyFor(path)));
    Optional.ofNullable(token)
        .ifPresent(value -> request.header("Authorization", "Bearer " + value));
    assertEquals(
        status,
        CLIENT.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
  }

  @Test
  void 신호는_수집용_토큰의_수집기로_저장된다() throws Exception {
    HEARTBEAT_COLLECTOR_ID.set(0);
    final HttpRequest request =
        HttpRequest.newBuilder(uri(HEARTBEAT))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer COLLECT")
            .POST(HttpRequest.BodyPublishers.ofString(HEARTBEAT_BODY))
            .build();
    final HttpResponse<String> response =
        CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    assertEquals(200, response.statusCode());
    assertEquals("{\"apps\":[]}", response.body());
    assertEquals(COLLECTOR_ID, HEARTBEAT_COLLECTOR_ID.get());
  }

  @Test
  void 로그인하면_상태는_보지만_신호는_보낼_수_없다() throws Exception {
    final CookieManager cookies = new CookieManager();
    final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
    assertEquals(200, send(client, HttpRequest.newBuilder(uri(TEST_LOGIN)).GET()));
    final String csrf =
        cookies.getCookieStore().getCookies().stream()
            .filter(cookie -> CSRF_COOKIE.equals(cookie.getName()))
            .map(HttpCookie::getValue)
            .findFirst()
            .orElseThrow();
    assertEquals(200, send(client, HttpRequest.newBuilder(uri("/collectors/status")).GET()));
    assertEquals(200, send(client, HttpRequest.newBuilder(uri(SUMMARY)).GET()));
    assertEquals(
        200, send(client, HttpRequest.newBuilder(uri("/notifications/channels")).GET()));
    assertEquals(
        200,
        send(
            client,
            HttpRequest.newBuilder(uri("/notifications/channels/1/test"))
                .header("X-XSRF-TOKEN", csrf)
                .POST(HttpRequest.BodyPublishers.noBody())));
    assertEquals(
        403,
        send(
            client,
            HttpRequest.newBuilder(uri(HEARTBEAT))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", csrf)
                .POST(HttpRequest.BodyPublishers.ofString(HEARTBEAT_BODY))));
  }

  @Test
  void 비밀번호가_만료되면_관리자_기능이_막힌다() throws Exception {
    final CookieManager cookies = new CookieManager();
    final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
    SESSION_STATUS.set(SessionService.SessionStatus.EXPIRED);
    try {
      assertEquals(200, send(client, HttpRequest.newBuilder(uri(TEST_LOGIN)).GET()));
      assertEquals(403, send(client, HttpRequest.newBuilder(uri("/collectors/status")).GET()));
      assertEquals(403, send(client, HttpRequest.newBuilder(uri(SUMMARY)).GET()));
    } finally {
      SESSION_STATUS.set(SessionService.SessionStatus.ACTIVE);
    }
  }

  private static int send(final HttpClient client, final HttpRequest.Builder request)
      throws Exception {
    return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
  }

  @RestController
  static class TestLoginController {

    private final LoginSession loginSession;

    TestLoginController(final LoginSession loginSession) {
      this.loginSession = loginSession;
    }

    @GetMapping(TEST_LOGIN)
    void login(final HttpServletRequest request, final HttpServletResponse response) {
      loginSession.start(UUID.randomUUID(), request, response);
    }
  }

  @Configuration
  @EnableAutoConfiguration(
      exclude = {DataSourceAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class})
  @Import({
    SecurityConfig.class,
    LoginSession.class,
    TestLoginController.class,
    LogsController.class,
    CollectorsController.class,
    CollectorsHeartbeatController.class,
    CollectorsStatusController.class,
    CollectorsLogFormatTestController.class,
    NotificationsChannelsController.class,
    DashboardSummaryController.class,
    IssuesTrendingController.class
  })
  static class TestServer {

    @Bean
    SessionService sessionService() {
      return new SessionService(null, null, null, null) {
        @Override
        public Optional<SessionStatus> statusOf(final UUID sessionKey) {
          return Optional.of(SESSION_STATUS.get());
        }
      };
    }

    @Bean
    TokensService tokensService() {
      return new TokensService(null, null) {
        @Override
        public boolean use(final String token) {
          return "READ".equals(token);
        }
      };
    }

    @Bean
    CollectorsService collectorsService() {
      return new CollectorsService(null, null, null) {
        @Override
        public Optional<Long> findIdByToken(final String token) {
          return Optional.of(COLLECTOR_ID).filter(id -> "COLLECT".equals(token));
        }
      };
    }

    @Bean
    CollectorsHeartbeatService collectorsHeartbeatService() {
      return new CollectorsHeartbeatService(null, null, null, null) {
        @Override
        public CollectorsHeartbeatDto.Post.Res save(
            final long collectorId, final CollectorsHeartbeatDto.Post.Req req) {
          HEARTBEAT_COLLECTOR_ID.set(collectorId);
          return new CollectorsHeartbeatDto.Post.Res(List.of());
        }
      };
    }

    @Bean
    CollectorsLogFormatTestService collectorsLogFormatTestService() {
      return new CollectorsLogFormatTestService(Clock.systemUTC());
    }

    @Bean
    CollectorsStatusService collectorsStatusService() {
      return new CollectorsStatusService(null, null, null) {
        @Override
        public List<CollectorsStatusVo.Get.Collector> findAll() {
          return List.of();
        }
      };
    }

    @Bean
    NotificationsChannelsService notificationsChannelsService() {
      return new NotificationsChannelsService(null, null, null) {
        @Override
        public List<NotificationsChannelsVo.Get.Channel> findAll() {
          return List.of();
        }

        @Override
        public NotificationsChannelsDto.Post.Test.Res test(final long id) {
          return new NotificationsChannelsDto.Post.Test.Res(true, null);
        }
      };
    }

    @Bean
    DashboardSummaryService dashboardSummaryService() {
      return new DashboardSummaryService(null, null, null) {
        @Override
        public DashboardSummaryDto.Get.Res find(final DashboardSummaryDto.Get.Req req) {
          return new DashboardSummaryDto.Get.Res(0, 0, Instant.EPOCH, 0);
        }
      };
    }

    @Bean
    IssuesTrendingService issuesTrendingService() {
      return new IssuesTrendingService(null, null, null) {
        @Override
        public List<IssuesTrendingVo.Get.Issue> findTrending(
            final IssuesTrendingDto.Get.Req req) {
          return List.of();
        }
      };
    }

    @Bean
    LogsService logsService() {
      return new LogsService(null, null, null, null, null, null) {
        @Override
        public void save(final LogsDto.Post.Req req) {}
      };
    }
  }
}
