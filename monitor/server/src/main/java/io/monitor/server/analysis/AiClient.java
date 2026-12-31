package io.monitor.server.analysis;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// OpenAI 호환 chat completions API. Ollama, vLLM 같은 사내 서버와 외부 AI 서비스가 함께 지원하는 형식이다
@Component
public class AiClient {

  private static final Logger log = LoggerFactory.getLogger(AiClient.class);
  private static final String PATH = "/chat/completions";
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
  // GPU 없는 사내 서버는 한 번 답하는 데 몇 분이 걸리기도 한다
  private static final Duration TIMEOUT = Duration.ofMinutes(5);
  private static final Duration TEST_TIMEOUT = Duration.ofSeconds(50);
  private static final int OK = 200;
  private static final Set<Integer> RETRIED_STATUSES = Set.of(429, 500, 502, 503, 504, 529);
  private static final List<Duration> RETRY_DELAYS =
      List.of(Duration.ofSeconds(3), Duration.ofSeconds(15));
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final HttpClient client =
      HttpClient.newBuilder()
          .connectTimeout(CONNECT_TIMEOUT)
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  JsonNode chat(
      final AiConfig config,
      final ArrayNode messages,
      final ArrayNode tools,
      final boolean toolsAllowed) {
    final String body = body(config, messages, tools, toolsAllowed);
    for (final Duration delay : RETRY_DELAYS) {
      final HttpResponse<String> response = send(config, body, TIMEOUT);
      if (!RETRIED_STATUSES.contains(response.statusCode())) {
        return messageOf(response);
      }
      log.info("AI 서버가 HTTP {}로 답해 {}초 뒤 다시 보냅니다", response.statusCode(), delay.toSeconds());
      sleep(delay);
    }
    return messageOf(send(config, body, TIMEOUT));
  }

  // 도구를 함께 보내 도구를 지원하는 모델인지도 확인한다
  public void test(final AiConfig config) {
    final ArrayNode messages = JSON.createArrayNode();
    messages.addObject().put("role", "user").put("content", "Reply with OK.");
    final ArrayNode tools = JSON.createArrayNode();
    final ObjectNode function = tools.addObject().put("type", "function").putObject("function");
    function.put("name", "ping").put("description", "Does nothing.");
    function.putObject("parameters").put("type", "object").putObject("properties");
    messageOf(send(config, body(config, messages, tools, true), TEST_TIMEOUT));
  }

  private static String body(
      final AiConfig config,
      final ArrayNode messages,
      final ArrayNode tools,
      final boolean toolsAllowed) {
    final ObjectNode body = JSON.createObjectNode();
    body.put("model", config.model());
    body.set("messages", messages);
    body.set("tools", tools);
    if (!toolsAllowed) {
      body.put("tool_choice", "none");
    }
    body.put("stream", false);
    return JSON.writeValueAsString(body);
  }

  private HttpResponse<String> send(
      final AiConfig config, final String body, final Duration timeout) {
    try {
      final HttpRequest.Builder request =
          HttpRequest.newBuilder(URI.create(config.baseUrl() + PATH))
              .timeout(timeout)
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
      if (config.apiKey() != null) {
        request.header("Authorization", "Bearer " + config.apiKey());
      }
      return client.send(
          request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (final HttpTimeoutException e) {
      throw new AiException(AiException.TIMEOUT);
    } catch (final IOException | IllegalArgumentException e) {
      throw new AiException(AiException.CONNECTION_FAILED);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AiException(AiException.INTERRUPTED);
    }
  }

  private static JsonNode messageOf(final HttpResponse<String> response) {
    if (response.statusCode() != OK) {
      throw new AiException(AiException.HTTP_PREFIX + response.statusCode());
    }
    try {
      final JsonNode message = JSON.readTree(response.body()).at("/choices/0/message");
      if (message.isObject()) {
        return message;
      }
    } catch (final JacksonException e) {
      log.debug("AI 서버의 응답이 JSON이 아닙니다", e);
    }
    throw new AiException(AiException.INVALID_RESPONSE);
  }

  private static void sleep(final Duration delay) {
    try {
      Thread.sleep(delay);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AiException(AiException.INTERRUPTED);
    }
  }
}
