package io.monitor.server.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.monitor.server.controller.McpTools;
import io.monitor.server.dto.IssuesDto;
import io.monitor.server.service.IssuesService;
import io.monitor.server.vo.IssuesVo;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AnalysisAgentTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final Instant SEEN = Instant.parse("2026-12-30T00:00:00Z");
  private static final AnalysisRequest REQUEST =
      new AnalysisRequest(7L, null, 24, "ko", "Asia/Seoul");

  private final Deque<String> answers = new ArrayDeque<>();
  private final List<JsonNode> requests = new ArrayList<>();
  private final List<String> steps = new ArrayList<>();
  private String authorization;
  private int status = 200;
  private HttpServer server;
  private AnalysisAgent agent;

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/v1/chat/completions",
        exchange -> {
          authorization = exchange.getRequestHeaders().getFirst("Authorization");
          requests.add(JSON.readTree(exchange.getRequestBody().readAllBytes()));
          String answer = answers.peek();
          if (answers.size() > 1) {
            answer = answers.poll();
          }
          final byte[] body = String.valueOf(answer).getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(status, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    final IssuesService issuesService =
        new IssuesService(null, null, null, null, null) {
          @Override
          public List<IssuesVo.Get.Issue> findRecent(final IssuesDto.Get.Req req) {
            return List.of(
                new IssuesVo.Get.Issue(
                    7, "order", "결제 실패", null, 3, SEEN, SEEN, List.of("PC1"), SEEN, null));
          }

          @Override
          public Optional<IssuesVo.Get.Issue> findById(final long id) {
            return Optional.empty();
          }
        };
    agent =
        new AnalysisAgent(
            new AiClient(),
            new AnalysisTools(new McpTools(issuesService, null)),
            Clock.systemUTC());
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private String run() {
    return run("key-1");
  }

  private String run(final String apiKey) {
    return agent.run(new AiConfig(base(), "test-model", apiKey), REQUEST, steps::add);
  }

  private String base() {
    return "http://localhost:" + server.getAddress().getPort() + "/v1";
  }

  private static String text(final String content) {
    return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":"
        + JSON.writeValueAsString(content)
        + "}}]}";
  }

  private static String toolCall(final String name, final String arguments) {
    return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":null,\"tool_calls\":["
        + "{\"id\":\"c1\",\"type\":\"function\",\"extra_content\":{\"signature\":\"s\"},"
        + "\"function\":{\"name\":\""
        + name
        + "\",\"arguments\":"
        + arguments
        + "}}]}}]}";
  }

  private JsonNode lastMessage(final int request) {
    final JsonNode messages = requests.get(request).path("messages");
    return messages.get(messages.size() - 1);
  }

  @Test
  void 도구_결과를_돌려주고_마지막_글을_결과로_쓴다() {
    answers.add(toolCall("list_issues", "\"{\\\"limit\\\":5}\""));
    answers.add(text("<think>음</think>\n결제 서버가 문제예요. [#7]"));
    assertEquals("결제 서버가 문제예요. [#7]", run());
    assertEquals(List.of("list_issues {\"limit\":5}"), steps);
    assertEquals("Bearer key-1", authorization);
    assertEquals("test-model", requests.getFirst().path("model").asString());
    assertEquals(5, requests.getFirst().path("tools").size());
    final JsonNode result = lastMessage(1);
    assertEquals("tool", result.path("role").asString());
    assertEquals("c1", result.path("tool_call_id").asString());
    assertTrue(result.path("content").asString().contains("결제 실패"), result::toString);
    assertEquals(
        "s", requests.get(1).at("/messages/2/tool_calls/0/extra_content/signature").asString());
  }

  @Test
  void 조회한_시각은_사용자의_시간대로_바꾸고_로그_안의_시각은_그대로_둔다() {
    assertEquals(
        "{\"loggedAt\":\"2026-12-30T09:00:00.5+09:00\",\"message\":\"at \\\"2026-12-30T00:00:00Z\\\"\"}",
        AnalysisTools.toLocalTimes(
            "{\"loggedAt\":\"2026-12-30T00:00:00.500Z\",\"message\":\"at \\\"2026-12-30T00:00:00Z\\\"\"}",
            ZoneId.of("Asia/Seoul")));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "login password=hunter2, user=kim|login password=***, user=kim",
        "{\\\"db_password\\\":\\\"p@ss\\\",\\\"a\\\":1}|{\\\"db_password\\\":\\\"***\\\",\\\"a\\\":1}",
        "Authorization: Bearer abc.def ok|Authorization: Bearer *** ok",
        "GET /a?api_key=k1&x=1|GET /a?api_key=***&x=1",
        "token expired for user 7|token expired for user 7"
      })
  void 비밀번호와_토큰은_가려서_보낸다(final String text, final String masked) {
    assertEquals(masked, AnalysisTools.maskSecrets(text));
  }

  @Test
  void 언어와_시간대와_이슈를_알려준다() {
    answers.add(text("끝"));
    run(null);
    assertNull(authorization);
    final String system = requests.getFirst().at("/messages/0/content").asString();
    assertTrue(system.contains("Korean") && system.contains("Asia/Seoul"), system);
    assertFalse(system.contains("%s"), system);
    assertTrue(requests.getFirst().at("/messages/1/content").asString().contains("issue id 7"));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "drop_table|\"{}\"|unknown tool",
        "get_issue|\"{\"|JSON object",
        "get_issue|{\"id\":2}|이슈가 없습니다",
        "list_issues|\"{\\\"limit\\\":0}\"|사이여야"
      })
  void 잘못된_도구_호출은_오류를_알려주고_계속한다(
      final String tool, final String arguments, final String error) {
    answers.add(toolCall(tool, arguments));
    answers.add(text("끝"));
    assertEquals("끝", run());
    assertTrue(lastMessage(1).path("content").asString().contains(error), lastMessage(1)::toString);
  }

  @Test
  void 같은_조회만_되풀이하면_한_번만_조회하고_끝내게_한다() {
    answers.add(toolCall("list_issues", "\"{}\""));
    final AiException e = assertThrows(AiException.class, this::run);
    assertEquals("no answer", e.getMessage());
    assertEquals(List.of("list_issues {}"), steps);
    assertEquals(13, requests.size());
    assertEquals("none", requests.getLast().path("tool_choice").asString());
    assertEquals(AnalysisPrompts.FINISH, lastMessage(12).path("content").asString());
  }

  @ParameterizedTest
  @CsvSource({"401,HTTP 401", "302,HTTP 302", "200,invalid response"})
  void 실패하면_응답_내용_없이_이유만_알려준다(final int code, final String reason) {
    status = code;
    answers.add("secret");
    assertEquals(reason, assertThrows(AiException.class, this::run).getMessage());
  }

  @Test
  void 연결하지_못하면_알려준다() throws IOException {
    final int port;
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    final AiConfig config = new AiConfig("http://localhost:" + port, "m", null);
    assertEquals(
        "connection failed",
        assertThrows(AiException.class, () -> new AiClient().test(config)).getMessage());
  }
}
