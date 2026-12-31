package io.monitor.server.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.security.SecurityConfig;
import io.monitor.server.service.CollectorsService;
import io.monitor.server.service.IssuesService;
import io.monitor.server.service.LogsService;
import io.monitor.server.service.SessionService;
import io.monitor.server.service.TokensService;
import io.monitor.server.vo.IssuesVo;
import io.monitor.server.vo.LogsVo;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class McpToolsTest {

  private static final Instant LAST_SEEN = Instant.parse("2026-11-01T00:00:00Z");
  private static final String LIST_TOOLS =
      "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
  private static final HttpClient CLIENT = HttpClient.newHttpClient();

  private static ConfigurableApplicationContext context;
  private static LogsDto.Get.Req logsReq;
  private static Instant firstSeen;
  private static int queries;

  @BeforeAll
  static void start() {
    context = new SpringApplicationBuilder(TestServer.class).run("--server.port=0");
  }

  @AfterAll
  static void stop() {
    context.close();
  }

  @BeforeEach
  void reset() {
    logsReq = null;
    firstSeen = LAST_SEEN;
    queries = 0;
  }

  @ParameterizedTest
  @CsvSource({"READ,200", "COLLECT,403", "wrong,401", ",401"})
  void 조회용_토큰만_쓸_수_있다(final String token, final int status) throws Exception {
    final HttpResponse<String> response = post(token, LIST_TOOLS);
    assertEquals(status, response.statusCode());
    assertTrue(response.headers().firstValue("WWW-Authenticate").isEmpty());
  }

  @Test
  void GET은_지원하지_않는다고_답한다() throws Exception {
    assertEquals(405, send(request("READ").GET()).statusCode());
  }

  @Test
  void 도구는_5개이고_모두_읽기_전용이다() throws Exception {
    final String body = post("READ", LIST_TOOLS).body();
    for (final String tool :
        List.of("list_issues", "get_issue", "search_logs", "count_logs", "count_logs_by_time")) {
      assertTrue(body.contains("\"name\":\"" + tool + "\""), body);
    }
    assertEquals(5, body.split("\"readOnlyHint\":true", -1).length - 1);
  }

  @Test
  void 인자를_생략하거나_비워도_조회한다() throws Exception {
    assertSuccess(call("list_issues", "{}"));
    assertSuccess(call("search_logs", "{\"app\":\"\",\"level\":\"error\"}"));
    assertEquals(
        new LogsDto.Get.Req(null, null, "ERROR", null, null, 24, null, null, null, null, 50),
        logsReq);
  }

  @Test
  void 이슈의_로그는_마지막_발생_시각을_기준으로_찾는다() throws Exception {
    final String body = call("get_issue", "{\"id\":1}");
    assertSuccess(body);
    assertTrue(body.contains("주문 실패") && body.contains("자 생략"), body);
    assertTrue(body.contains("2026-11-01T00:00:00Z"), body);
    assertEquals(LAST_SEEN.plusSeconds(1), logsReq.to());
    assertEquals(1L, logsReq.issueId());
  }

  @ParameterizedTest
  @CsvSource({"P1D,P1D", "P30D,P7D"})
  void 이슈의_로그는_처음_발생한_뒤의_최근_7일에서_찾는다(
      final Duration firstSeenBefore, final Duration fromBefore) throws Exception {
    firstSeen = LAST_SEEN.minus(firstSeenBefore);
    assertSuccess(call("get_issue", "{\"id\":1}"));
    assertEquals(LAST_SEEN.minus(fromBefore), logsReq.from());
  }

  @Test
  void 없는_이슈는_이해할_수_있는_오류를_준다() throws Exception {
    assertError(call("get_issue", "{\"id\":2}"), "id가 2인 이슈가 없습니다");
  }

  @Test
  void 건수를_앱과_레벨별로_합산한다() throws Exception {
    final String body = call("count_logs", "{}");
    assertSuccess(body);
    assertTrue(body.contains("{\\\"order\\\":{\\\"ERROR\\\":3}}"), body);
  }

  @Test
  void 시간별_건수는_구간으로_묶고_0건은_뺀다() throws Exception {
    final String hourly = call("count_logs_by_time", "{\"hours\":24}");
    assertSuccess(hourly);
    assertTrue(
        hourly.contains("{\\\"order\\\":{\\\"ERROR\\\":{\\\"1970-01-01T00:00:00Z\\\":3}}}"),
        hourly);
    assertTrue(call("count_logs_by_time", "{\"app\":\"pay\"}").contains("\"text\":\"{}\""));
  }

  @Test
  void 시간대가_있는_시각을_받는다() throws Exception {
    final String from = Instant.now().minusSeconds(60).toString().substring(0, 19) + "+00:00";
    assertSuccess(call("search_logs", "{\"from\":\"" + from + "\"}"));
    assertEquals(Instant.parse(from.replace("+00:00", "Z")), logsReq.from());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "list_issues {'limit':0}",
        "list_issues {'limit':101}",
        "search_logs {'limit':201}",
        "search_logs {'hours':0}",
        "search_logs {'hours':2147483647}",
        "search_logs {'from':'어제'}",
        "search_logs {'from':'2026-12-04T09:00:00'}",
        "search_logs {'to':'0001-01-01T00:00:00Z'}",
        "search_logs {'from':'2026-12-04T09:00:00Z','to':'2026-12-04T09:00:00Z'}",
        "count_logs {'minutes':0}",
        "count_logs {'minutes':61}",
        "count_logs_by_time {'hours':0}",
        "count_logs_by_time {'hours':169}",
        "get_issue {}"
      })
  void 잘못된_값은_조회하지_않고_오류를_준다(final String toolAndArguments) throws Exception {
    final String[] parts = toolAndArguments.split(" ", 2);
    assertError(call(parts[0], parts[1].replace('\'', '"')), "");
    assertEquals(0, queries);
  }

  private static void assertSuccess(final String body) {
    assertTrue(body.contains("\"result\""), body);
    assertFalse(body.contains("\"isError\":true"), body);
  }

  private static void assertError(final String body, final String message) {
    assertTrue(body.contains("\"isError\":true") && body.contains(message), body);
  }

  private static String call(final String tool, final String arguments) throws Exception {
    return post(
            "READ",
            "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\""
                + tool
                + "\",\"arguments\":"
                + arguments
                + "}}")
        .body();
  }

  private static HttpResponse<String> post(final String token, final String body)
      throws IOException, InterruptedException {
    return send(request(token).POST(HttpRequest.BodyPublishers.ofString(body)));
  }

  private static HttpResponse<String> send(final HttpRequest.Builder request)
      throws IOException, InterruptedException {
    return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static HttpRequest.Builder request(final String token) {
    final String port = context.getEnvironment().getProperty("local.server.port");
    final HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/mcp"))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream");
    Optional.ofNullable(token)
        .ifPresent(value -> request.header("Authorization", "Bearer " + value));
    return request;
  }

  @Configuration
  @EnableAutoConfiguration(
      exclude = {DataSourceAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class})
  @Import({SecurityConfig.class, McpTools.class})
  static class TestServer {

    @Bean
    SessionService sessionService() {
      return new SessionService(null, null, null, null);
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
          return Optional.of(1L).filter(id -> "COLLECT".equals(token));
        }
      };
    }

    @Bean
    IssuesService issuesService() {
      return new IssuesService(null, null, null, null, null) {
        @Override
        public List<IssuesVo.Get.Issue> findRecent(final IssuesDto.Get.Req req) {
          queries++;
          return List.of();
        }

        @Override
        public Optional<IssuesVo.Get.Issue> findById(final long id) {
          queries++;
          return Optional.of(
                  new IssuesVo.Get.Issue(
                      1,
                      "order",
                      "주문 실패",
                      null,
                      1,
                      firstSeen,
                      LAST_SEEN,
                      List.of("PC1"),
                      firstSeen,
                      null))
              .filter(issue -> issue.id() == id);
        }
      };
    }

    @Bean
    LogsService logsService() {
      return new LogsService(null, null, null, null, null, null) {
        @Override
        public List<LogsVo.Get.Log> findRecent(final LogsDto.Get.Req req) {
          queries++;
          logsReq = req;
          return List.of(
              new LogsVo.Get.Log(
                  1, LAST_SEEN, "PC1", "order", "ERROR", "x", "가".repeat(9_000), 1L));
        }

        @Override
        public LogsDto.Get.Counts.Res count(final LogsDto.Get.Counts.Req req) {
          queries++;
          return new LogsDto.Get.Counts.Res(
              10, 0, 1, Map.of("order", Map.of("ERROR", new long[] {1, 2})));
        }
      };
    }
  }
}
