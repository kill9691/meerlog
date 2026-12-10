package io.monitor.server.logformat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LogFormatCasesTest {

  private static final String CASES = "/logformat/log-format-cases.json";
  private static final char PADDING = 'x';

  private static final JsonNode ROOT = readCases();
  private static final Clock CLOCK =
      Clock.fixed(
          Instant.parse(ROOT.get("now").asString()), ZoneId.of(ROOT.get("timeZone").asString()));

  private static JsonNode readCases() {
    try (InputStream input = LogFormatCasesTest.class.getResourceAsStream(CASES)) {
      return JsonMapper.builder().build().readTree(input);
    } catch (final IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static String formatOf(final JsonNode testCase) {
    final StringBuilder format = new StringBuilder(testCase.get("format").asString());
    if (testCase.has("padTo")) {
      while (format.length() < testCase.get("padTo").asInt()) {
        format.append(PADDING);
      }
    }
    return format.toString();
  }

  private static String textOrNull(final JsonNode node, final String field) {
    final JsonNode value = node.get(field);
    if (value == null || value.isNull()) {
      return null;
    }
    return value.asString();
  }

  @TestFactory
  Stream<DynamicTest> 잘못된_형식은_문제_코드를_낸다() {
    return ROOT.get("problems").valueStream()
        .map(
            testCase ->
                DynamicTest.dynamicTest(
                    testCase.get("name").asString(),
                    () -> {
                      final InvalidLogFormatException e =
                          assertThrows(
                              InvalidLogFormatException.class,
                              () -> LogFormatSyntax.compile(formatOf(testCase)));
                      assertEquals(
                          LogFormatProblem.valueOf(testCase.get("problem").asString()),
                          e.problem());
                    }));
  }

  @TestFactory
  Stream<DynamicTest> 형식으로_줄을_나눈다() {
    return ROOT.get("formats").valueStream()
        .flatMap(
            testCase ->
                testCase.get("lines").valueStream()
                    .map(
                        line ->
                            DynamicTest.dynamicTest(
                                testCase.get("name").asString()
                                    + " | "
                                    + line.get("line").asString(),
                                () -> assertLine(formatOf(testCase), line))));
  }

  private static void assertLine(final String format, final JsonNode expected)
      throws InvalidLogFormatException {
    final CompiledLogFormat compiled = LogFormatSyntax.compile(format);
    final String line = expected.get("line").asString();
    if (expected.has("timedOut")) {
      assertThrows(
          LogFormatTimeoutException.class,
          () -> compiled.parse(line, CLOCK, CompiledLogFormat.LINE_TIME_LIMIT));
      return;
    }
    final Optional<ParsedLogLine> parsed =
        compiled.parse(line, CLOCK, CompiledLogFormat.LINE_TIME_LIMIT);
    assertEquals(expected.get("start").asBoolean(), parsed.isPresent());
    if (parsed.isEmpty()) {
      return;
    }
    final ParsedLogLine actual = parsed.get();
    assertTrue(expected.has("time"));
    assertEquals(
        textOrNull(expected, "time"),
        Optional.ofNullable(actual.time()).map(Instant::toString).orElse(null));
    assertEquals(textOrNull(expected, "level"), actual.level());
    assertEquals(textOrNull(expected, "logger"), actual.logger());
    assertEquals(textOrNull(expected, "message"), actual.message());
  }
}
