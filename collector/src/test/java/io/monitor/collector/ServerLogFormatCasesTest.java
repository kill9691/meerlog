package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class ServerLogFormatCasesTest {

  private static final String CASES = "/logformat/log-format-cases.json";
  private static final String APP = "app";
  private static final char PADDING = 'x';

  private static final JsonNode ROOT = load();
  private static final Clock CLOCK =
      Clock.fixed(
          Instant.parse(ROOT.get("now").stringValue()),
          ZoneId.of(ROOT.get("timeZone").stringValue()));

  @TestFactory
  Stream<DynamicTest> 서버_표의_틀린_형식은_같은_문제_코드() {
    return stream(ROOT.get("problems"))
        .map(
            item ->
                DynamicTest.dynamicTest(
                    item.get("name").stringValue(),
                    () -> {
                      final InvalidLogFormatException e =
                          assertThrows(
                              InvalidLogFormatException.class,
                              () -> LogFormatSyntax.compile(format(item)));
                      assertEquals(item.get("problem").stringValue(), e.problem().name());
                    }));
  }

  @TestFactory
  Stream<DynamicTest> 서버_표의_줄은_같은_결과() {
    return stream(ROOT.get("formats"))
        .flatMap(
            item ->
                stream(item.get("lines"))
                    .map(
                        line ->
                            DynamicTest.dynamicTest(
                                item.get("name").stringValue()
                                    + " | "
                                    + line.get("line").stringValue(),
                                () -> assertLine(format(item), line))));
  }

  private static void assertLine(final String formatText, final JsonNode expected)
      throws InvalidLogFormatException {
    final CustomLogFormat format = CustomLogFormat.compile(formatText, APP, CLOCK);
    final String line = expected.get("line").stringValue();
    if (expected.has("timedOut")) {
      assertTimedOut(format, line);
      return;
    }
    final LogLine read = format.read(line);
    if (!expected.get("start").booleanValue()) {
      assertEquals(LogLine.CONTINUATION, read);
      return;
    }
    final LogLine.Start start = assertInstanceOf(LogLine.Start.class, read);
    assertEquals(expectedTime(expected.get("time")), start.time());
    assertEquals(expected.get("level").stringValue(), start.level());
    assertEquals(expectedLogger(expected.get("logger")), start.logger());
    assertEquals(expected.get("message").stringValue(), start.message());
  }

  private static void assertTimedOut(final CustomLogFormat format, final String line) {
    for (int i = 0; i < CustomLogFormat.TIMEOUTS_TO_STOP; i++) {
      assertEquals(LogLine.CONTINUATION, format.read(line));
    }
    assertTrue(format.stopped());
  }

  private static Instant expectedTime(final JsonNode time) {
    if (time.isNull()) {
      return CLOCK.instant();
    }
    return Instant.parse(time.stringValue());
  }

  private static String expectedLogger(final JsonNode logger) {
    if (logger.isNull()) {
      return APP;
    }
    return logger.stringValue();
  }

  private static String format(final JsonNode item) {
    final StringBuilder format = new StringBuilder(item.get("format").stringValue());
    final JsonNode padTo = item.get("padTo");
    if (padTo != null) {
      while (format.length() < padTo.intValue()) {
        format.append(PADDING);
      }
    }
    return format.toString();
  }

  private static Stream<JsonNode> stream(final JsonNode array) {
    final Stream.Builder<JsonNode> items = Stream.builder();
    array.forEach(items::add);
    return items.build();
  }

  private static JsonNode load() {
    try (InputStream in = ServerLogFormatCasesTest.class.getResourceAsStream(CASES)) {
      return new ObjectMapper().readTree(in);
    } catch (final IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
