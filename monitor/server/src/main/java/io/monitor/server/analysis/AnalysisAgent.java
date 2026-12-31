package io.monitor.server.analysis;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// AI가 도구로 로그를 조회하게 하고, 더 조회하지 않고 쓴 글을 분석 결과로 돌려준다
@Component
public class AnalysisAgent {

  private static final int MAX_ROUNDS = 12;
  private static final int MAX_TOOL_CHARS = 100_000;
  private static final int MAX_STEP_CHARS = 300;
  private static final Duration MAX_LOOKUP_TIME = Duration.ofMinutes(15);
  private static final String ROLE = "role";
  private static final String CONTENT = "content";
  private static final String TOOL_CALLS = "tool_calls";
  // 추론 모델이 답 앞에 붙이는 생각 과정
  private static final Pattern THINKING = Pattern.compile("(?s)^\\s*<think>.*?</think>");
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final AiClient aiClient;
  private final AnalysisTools analysisTools;
  private final Clock clock;

  public AnalysisAgent(
      final AiClient aiClient, final AnalysisTools analysisTools, final Clock clock) {
    this.aiClient = aiClient;
    this.analysisTools = analysisTools;
    this.clock = clock;
  }

  String run(final AiConfig config, final AnalysisRequest request, final Consumer<String> onStep) {
    final ZoneId zone = ZoneId.of(request.timeZone());
    final Instant startedAt = clock.instant();
    final ArrayNode tools = analysisTools.definitions();
    final ArrayNode messages = JSON.createArrayNode();
    addMessage(messages, "system", AnalysisPrompts.system(request));
    addMessage(messages, "user", AnalysisPrompts.user(request, startedAt));
    final Set<String> called = new HashSet<>();
    int toolChars = 0;
    for (int round = 0; round < MAX_ROUNDS; round++) {
      final JsonNode answer = aiClient.chat(config, messages, tools, true);
      final JsonNode toolCalls = answer.path(TOOL_CALLS);
      if (toolCalls.isEmpty()) {
        final String text = textOf(answer);
        if (!text.isEmpty()) {
          return text;
        }
        break;
      }
      addToolCalls(messages, answer);
      for (final JsonNode toolCall : toolCalls) {
        toolChars += callTool(messages, toolCall, called, zone, onStep);
      }
      if (toolChars > MAX_TOOL_CHARS
          || Duration.between(startedAt, clock.instant()).compareTo(MAX_LOOKUP_TIME) > 0) {
        break;
      }
    }
    addMessage(messages, "user", AnalysisPrompts.FINISH);
    final String text = textOf(aiClient.chat(config, messages, tools, false));
    if (text.isEmpty()) {
      throw new AiException(AiException.NO_ANSWER);
    }
    return text;
  }

  private int callTool(
      final ArrayNode messages,
      final JsonNode toolCall,
      final Set<String> called,
      final ZoneId zone,
      final Consumer<String> onStep) {
    final String name = toolCall.path("function").path("name").asString("");
    final String arguments = argumentsOf(toolCall);
    final String step = name + " " + arguments;
    final String result;
    if (called.add(step)) {
      onStep.accept(shorten(step));
      result = analysisTools.call(name, arguments, zone);
    } else {
      result = AnalysisPrompts.REPEATED;
    }
    messages
        .addObject()
        .put(ROLE, "tool")
        .put("tool_call_id", toolCall.path("id").asString(""))
        .put(CONTENT, result);
    return result.length();
  }

  // 인자를 문자열이 아니라 객체로 주는 서버도 있다
  private static String argumentsOf(final JsonNode toolCall) {
    final JsonNode arguments = toolCall.path("function").path("arguments");
    if (arguments.isObject()) {
      return arguments.toString();
    }
    return arguments.asString("").replace("\0", "").strip();
  }

  // tool_calls는 받은 그대로 돌려준다. 서비스가 자기만의 값(서명 등)을 넣어 다시 확인하기도 한다
  private static void addToolCalls(final ArrayNode messages, final JsonNode answer) {
    final ObjectNode message = messages.addObject().put(ROLE, "assistant");
    message.put(CONTENT, answer.path(CONTENT).asString(""));
    message.set(TOOL_CALLS, answer.path(TOOL_CALLS));
  }

  private static void addMessage(final ArrayNode messages, final String role, final String text) {
    messages.addObject().put(ROLE, role).put(CONTENT, text);
  }

  private static String textOf(final JsonNode answer) {
    return THINKING
        .matcher(answer.path(CONTENT).asString(""))
        .replaceFirst("")
        .replace("\0", "")
        .strip();
  }

  private static String shorten(final String step) {
    if (step.length() <= MAX_STEP_CHARS) {
      return step;
    }
    return step.substring(0, MAX_STEP_CHARS) + "…";
  }
}
