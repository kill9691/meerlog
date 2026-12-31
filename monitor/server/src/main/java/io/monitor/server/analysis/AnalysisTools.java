package io.monitor.server.analysis;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import io.monitor.server.controller.McpTools;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.ai.mcp.annotation.provider.tool.SyncStatelessMcpToolProvider;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// 외부 AI 도구에 여는 읽기 전용 MCP 도구를 내장 에이전트도 그대로 쓴다
@Component
public class AnalysisTools {

  private static final int MAX_RESULT_CHARS = 20_000;
  // 값이나 키 전체가 UTC 시각인 것만 찾는다
  private static final Pattern UTC_TIME =
      Pattern.compile("(?<=[^\\\\]\")\\d{4}-\\d\\d-\\d\\dT[\\d:.]+Z(?=\")");
  // 흔한 이름의 비밀 값. 이름 없이 남은 값은 찾지 못한다
  private static final Pattern SECRET =
      Pattern.compile(
          "(?i)((?:password|passwd|pwd|secret|token|api[-_]?key|authorization)"
              + "(?:\\\\?[\"'])?\\s*[:=]\\s*(?:\\\\?[\"'])?(?:(?:Bearer|Basic)\\s+)?)"
              + "[^\\s\"'\\\\,;&]+");
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final TypeReference<Map<String, Object>> ARGUMENTS = new TypeReference<>() {};

  private final Map<String, SyncToolSpecification> specifications;

  public AnalysisTools(final McpTools mcpTools) {
    this.specifications =
        new SyncStatelessMcpToolProvider(List.of(mcpTools))
            .getToolSpecifications().stream()
                .collect(
                    Collectors.toMap(
                        specification -> specification.tool().name(), Function.identity()));
  }

  ArrayNode definitions() {
    final ArrayNode definitions = JSON.createArrayNode();
    specifications.values().stream()
        .map(SyncToolSpecification::tool)
        .forEach(
            tool -> {
              final ObjectNode function =
                  definitions.addObject().put("type", "function").putObject("function");
              function.put("name", tool.name()).put("description", tool.description());
              function.set("parameters", JSON.valueToTree(tool.inputSchema()));
            });
    return definitions;
  }

  // 잘못 부르면 AI가 고쳐서 다시 부를 수 있게 오류를 글로 돌려준다
  String call(final String name, final String arguments, final ZoneId zone) {
    final SyncToolSpecification specification = specifications.get(name);
    if (specification == null) {
      return "Error: unknown tool. Available tools: " + String.join(", ", specifications.keySet());
    }
    final Map<String, Object> values;
    try {
      values = parse(arguments);
    } catch (final JacksonException e) {
      return "Error: arguments must be a JSON object.";
    }
    final McpSchema.CallToolResult result =
        specification
            .callHandler()
            .apply(
                McpTransportContext.EMPTY,
                McpSchema.CallToolRequest.builder(name).arguments(values).build());
    final String text =
        result.content().stream()
            .filter(McpSchema.TextContent.class::isInstance)
            .map(content -> ((McpSchema.TextContent) content).text())
            .collect(Collectors.joining("\n"));
    return shorten(maskSecrets(toLocalTimes(text, zone)));
  }

  static String maskSecrets(final String text) {
    return SECRET.matcher(text).replaceAll("$1***");
  }

  // 작은 모델은 시간대를 자주 잘못 바꾸므로 미리 바꿔서 준다. 로그 메시지 안의 시각은 그대로 둔다
  static String toLocalTimes(final String json, final ZoneId zone) {
    return UTC_TIME
        .matcher(json)
        .replaceAll(
            time ->
                DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                    Instant.parse(time.group()).atZone(zone)));
  }

  private static Map<String, Object> parse(final String arguments) {
    if (arguments.isBlank()) {
      return Map.of();
    }
    final Map<String, Object> values = JSON.readValue(arguments, ARGUMENTS);
    if (values == null) {
      return Map.of();
    }
    return values;
  }

  private static String shorten(final String text) {
    if (text.length() <= MAX_RESULT_CHARS) {
      return text;
    }
    return text.substring(0, MAX_RESULT_CHARS)
        + "\n... (truncated. Narrow the conditions or lower the limit.)";
  }
}
