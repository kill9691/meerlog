package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

class LogFormatCasesTest {

  private static final String CASES = "/log-format-cases.json";
  private static final String APP = "app";
  private static final char PAD = 'x';

  private static final JsonNode ROOT = load();
  private static final Clock CLOCK =
      Clock.fixed(
          Instant.parse(ROOT.get("now").stringValue()),
          ZoneId.of(ROOT.get("timeZone").stringValue()));

  @TestFactory
  Stream<DynamicTest> 틀린_형식은_정해진_문제_코드로_거절한다() {
    return stream(ROOT.get("invalid"))
        .map(
            item ->
                DynamicTest.dynamicTest(
                    item.toString(),
                    () -> {
                      final InvalidLogFormatException e =
                          assertThrows(
                              InvalidLogFormatException.class,
                              () -> LogFormatSyntax.compile(format(item)));
                      assertEquals(item.get("problem").stringValue(), e.problem().name());
                    }));
  }

  @TestFactory
  Stream<DynamicTest> 맞는_형식은_컴파일된다() {
    return stream(ROOT.get("valid"))
        .map(
            item ->
                DynamicTest.dynamicTest(
                    item.toString(), () -> LogFormatSyntax.compile(format(item))));
  }

  @TestFactory
  Stream<DynamicTest> 줄마다_시작_여부와_값을_읽는다() {
    return stream(ROOT.get("lines"))
        .map(item -> DynamicTest.dynamicTest(item.toString(), () -> assertLine(item)));
  }

  private static void assertLine(final JsonNode item) throws InvalidLogFormatException {
    final CustomLogFormat format = CustomLogFormat.compile(format(item), APP, CLOCK);
    final LogLine read = format.read(item.get("line").stringValue());
    if (!item.get("start").booleanValue()) {
      assertEquals(LogLine.CONTINUATION, read);
      return;
    }
    final LogLine.Start start = assertInstanceOf(LogLine.Start.class, read);
    assertEquals(expectedTime(item.get("time")), start.time());
    assertEquals(item.get("level").stringValue(), start.level());
    assertEquals(expectedLogger(item.get("logger")), start.logger());
    assertEquals(item.get("message").stringValue(), start.message());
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
    final String format = item.get("format").stringValue();
    final JsonNode padTo = item.get("padTo");
    if (padTo == null) {
      return format;
    }
    return format + String.valueOf(PAD).repeat(padTo.intValue() - format.length());
  }

  private static Stream<JsonNode> stream(final JsonNode array) {
    final Stream.Builder<JsonNode> items = Stream.builder();
    array.forEach(items::add);
    return items.build();
  }

  private static JsonNode load() {
    try (InputStream in = LogFormatCasesTest.class.getResourceAsStream(CASES)) {
      return new ObjectMapper().readTree(in);
    } catch (final IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
