package io.monitor.server.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.monitor.server.controller.CollectorsController;
import io.monitor.server.controller.LogsController;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.service.CollectorsService;
import io.monitor.server.service.LogsService;
import io.monitor.server.service.SessionService;
import io.monitor.server.service.TokensService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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

class SecurityConfigTest {

  private static final HttpClient CLIENT = HttpClient.newHttpClient();
  private static final String LOGS = "{\"host\":\"PC1\",\"app\":\"order\",\"logs\":[]}";

  private static ConfigurableApplicationContext context;

  @BeforeAll
  static void start() {
    context = new SpringApplicationBuilder(TestServer.class).run("--server.port=0");
  }

  @AfterAll
  static void stop() {
    context.close();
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
    "GET,/collectors/1,,401"
  })
  void 토큰마다_정해진_경로만_쓸_수_있다(
      final String method, final String path, final String token, final int status)
      throws Exception {
    final String port = context.getEnvironment().getProperty("local.server.port");
    final HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .method(method, HttpRequest.BodyPublishers.ofString(LOGS));
    Optional.ofNullable(token)
        .ifPresent(value -> request.header("Authorization", "Bearer " + value));
    assertEquals(
        status,
        CLIENT.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
  }

  @Configuration
  @EnableAutoConfiguration(
      exclude = {DataSourceAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class})
  @Import({SecurityConfig.class, LogsController.class, CollectorsController.class})
  static class TestServer {

    @Bean
    SessionService sessionService() {
      return new SessionService(null, null);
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
        public boolean isCollectorToken(final String token) {
          return "COLLECT".equals(token);
        }
      };
    }

    @Bean
    LogsService logsService() {
      return new LogsService(null, null, null, null) {
        @Override
        public void save(final LogsDto.Post.Req req) {}
      };
    }
  }
}
