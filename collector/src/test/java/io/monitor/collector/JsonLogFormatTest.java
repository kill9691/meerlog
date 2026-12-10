package io.monitor.collector;

import static io.monitor.collector.ParsedLogs.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonLogFormatTest {

  @Test
  void Spring_Boot_ECS_형식() {
    final List<LogEvent> events =
        parse(
            "{\"@timestamp\":\"2026-12-09T01:00:00.123Z\",\"log\":{\"level\":\"ERROR\","
                + "\"logger\":\"com.example.OrderService\"},\"message\":\"Failed\","
                + "\"error\":{\"type\":\"java.lang.IllegalStateException\",\"message\":\"boom\","
                + "\"stack_trace\":\"java.lang.IllegalStateException: boom\\n\\tat"
                + " com.example.OrderService.create(OrderService.java:10)\\n\"}}");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123Z"),
                "ERROR",
                "com.example.OrderService",
                "Failed\n"
                    + "java.lang.IllegalStateException: boom\n"
                    + "\tat com.example.OrderService.create(OrderService.java:10)")),
        events);
  }

  @Test
  void pino_형식() {
    final List<LogEvent> events =
        parse(
            "{\"level\":50,\"time\":1796778000123,\"msg\":\"Failed\",\"err\":{\"type\":\"Error\","
                + "\"message\":\"boom\",\"stack\":\"Error: boom\\n    at create"
                + " (/app/orders.js:10:5)\"}}");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.ofEpochMilli(1796778000123L),
                "ERROR",
                "json",
                "Failed\nError: boom\n    at create (/app/orders.js:10:5)")),
        events);
  }

  @Test
  void structlog_형식() {
    final List<LogEvent> events =
        parse(
            "{\"event\":\"Failed\",\"level\":\"error\",\"timestamp\":\"2026-12-09T01:00:00Z\","
                + "\"logger\":\"app.orders\",\"exception\":\"Traceback (most recent call last):\\n"
                + "  File \\\"/app/app/orders.py\\\", line 42, in create\\n"
                + "ZeroDivisionError: division by zero\"}");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00Z"),
                "ERROR",
                "app.orders",
                "Failed\n"
                    + "Traceback (most recent call last):\n"
                    + "  File \"/app/app/orders.py\", line 42, in create\n"
                    + "ZeroDivisionError: division by zero")),
        events);
  }

  @Test
  void 점_들어간_키와_epoch_초() {
    final List<LogEvent> events =
        parse(
            "{\"log.level\":\"warning\",\"log.logger\":\"zap\",\"msg\":\"x\","
                + "\"ts\":1796778000.5}");

    assertEquals(
        List.of(new LogEvent(Instant.ofEpochSecond(1796778000, 500_000_000), "WARN", "zap", "x")),
        events);
  }

  @Test
  void Serilog_컴팩트는_등급이_없으면_INFO() {
    final List<LogEvent> events =
        parse(
            "{\"@t\":\"2026-12-09T10:00:00.1234567+09:00\",\"@mt\":\"Hello {Name}\","
                + "\"SourceContext\":\"App.Program\"}",
            "{\"@t\":\"2026-12-09T10:00:01+09:00\",\"@mt\":\"Bad\",\"@l\":\"Fatal\","
                + "\"@x\":\"System.Exception: boom\"}");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.1234567Z"),
                "INFO",
                "App.Program",
                "Hello {Name}"),
            new LogEvent(
                Instant.parse("2026-12-09T01:00:01Z"),
                "ERROR",
                "json",
                "Bad\nSystem.Exception: boom")),
        events);
  }

  @Test
  void 오프셋_없는_시각은_수집기_시간대_못_읽거나_없으면_읽은_시각() {
    final List<LogEvent> events =
        parse(
            "{\"timestamp\":\"2026-12-09 10:00:00,123\",\"message\":\"a\"}",
            "{\"time\":\"yesterday\",\"message\":\"b\"}",
            "{\"message\":\"c\"}");

    assertEquals(
        List.of(
            Instant.parse("2026-12-09T01:00:00.123Z"),
            ParsedLogs.NOW.instant(),
            ParsedLogs.NOW.instant()),
        events.stream().map(LogEvent::time).toList());
  }

  @Test
  void 메시지_없이_스택만_있으면_스택만() {
    assertEquals(
        "Error: boom\n    at x",
        parse("{\"stack\":\"Error: boom\\n    at x\"}").get(0).message());
  }

  @Test
  void 메시지와_스택이_모두_없는_줄은_건너뛴다() {
    final List<LogEvent> events =
        parse("{\"msg\":\"a\"}", "이어지는 줄", "{\"level\":\"info\"}", "버려지는 줄", "{\"msg\":\"b\"}");

    assertEquals(List.of("a\n이어지는 줄", "b"), events.stream().map(LogEvent::message).toList());
  }

  @Test
  void 너무_긴_메시지는_자른다() {
    final String longMessage = "x".repeat(LogParser.MAX_MESSAGE_CHARS + 10);

    assertEquals(
        LogParser.MAX_MESSAGE_CHARS,
        parse("{\"msg\":\"" + longMessage + "\"}").get(0).message().length());
  }

  @Test
  void JSON_파일에_섞인_다른_형식_줄은_앞_로그에_붙인다() {
    final List<LogEvent> events =
        parse("{\"msg\":\"a\"}", "10:00:00.000 [main] INFO a.B - logback 같은 줄", "{bad json");

    assertEquals(
        List.of("a\n10:00:00.000 [main] INFO a.B - logback 같은 줄\n{bad json"),
        events.stream().map(LogEvent::message).toList());
  }
  @Test
  void epoch_숫자는_크기로_초_밀리초_마이크로초_나노초를_구분한다() {
    final List<LogEvent> events =
        parse(
            "{\"ts\":1796778000,\"msg\":\"s\"}",
            "{\"ts\":1796778000123,\"msg\":\"ms\"}",
            "{\"ts\":1796778000123456,\"msg\":\"us\"}",
            "{\"ts\":1796778000123456789,\"msg\":\"ns\"}");

    assertEquals(
        List.of(
            Instant.parse("2026-12-09T01:00:00Z"),
            Instant.parse("2026-12-09T01:00:00.123Z"),
            Instant.parse("2026-12-09T01:00:00.123456Z"),
            Instant.parse("2026-12-09T01:00:00.123456789Z")),
        events.stream().map(LogEvent::time).toList());
  }

  @Test
  void 범위_밖이거나_읽을_수_없는_시각은_다음_후보_없으면_읽은_시각() {
    final List<LogEvent> events =
        parse(
            "{\"time\":12,\"msg\":\"a\"}",
            "{\"time\":-1e20,\"msg\":\"b\"}",
            "{\"time\":1e400,\"msg\":\"c\"}",
            "{\"time\":-99999999999999999,\"msg\":\"d\"}",
            "{\"time\":\"1999-01-01T00:00:00Z\",\"msg\":\"e\"}",
            "{\"time\":\"2026-12-11T00:00:00Z\",\"msg\":\"f\"}",
            "{\"time\":\"+999999999-12-31T23:59:59Z\",\"msg\":\"g\"}",
            "{\"time\":12,\"ts\":1796778000,\"msg\":\"h\"}",
            "{\"ts\":20243522073.709551616,\"msg\":\"i\"}");

    final Instant now = ParsedLogs.NOW.instant();
    assertEquals(
        List.of(now, now, now, now, now, now, now, Instant.parse("2026-12-09T01:00:00Z"), now),
        events.stream().map(LogEvent::time).toList());
  }

  @Test
  void Monolog_JSON은_level_name_datetime_channel과_예외를_PHP_모양으로() {
    final List<LogEvent> events =
        parse(
            "{\"message\":\"Order failed\",\"context\":{\"exception\":{\"class\":"
                + "\"RuntimeException\",\"message\":\"boom\",\"code\":0,"
                + "\"file\":\"/app/src/Foo.php:12\",\"trace\":[\"/app/src/Bar.php:30\","
                + "\"internal[call]:0\",\"odd\"]}},\"level\":400,\"level_name\":\"ERROR\","
                + "\"channel\":\"app\",\"datetime\":\"2026-12-09T10:00:00.123456+09:00\","
                + "\"extra\":{}}");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123456Z"),
                "ERROR",
                "app",
                "Order failed\n"
                    + "RuntimeException: boom in /app/src/Foo.php:12\n"
                    + "Stack trace:\n"
                    + "#0 /app/src/Bar.php(30)\n"
                    + "#1 internal[call]:0\n"
                    + "#2 odd")),
        events);
  }

  @Test
  void Monolog_JSON_스택_없는_예외와_숫자_등급() {
    final List<LogEvent> events =
        parse(
            "{\"message\":\"m\",\"context\":{\"exception\":{\"class\":\"App\\\\Err\","
                + "\"message\":\"\",\"file\":\"/a.php:1\"}},\"level\":300,\"channel\":\"c\"}",
            "{\"message\":\"n\",\"level\":250}",
            "{\"message\":\"e\",\"level\":600}",
            "{\"message\":\"d\",\"level\":100}");

    assertEquals("m\nApp\\Err:  in /a.php:1", events.get(0).message());
    assertEquals(
        List.of("WARN", "INFO", "ERROR", "DEBUG"),
        events.stream().map(LogEvent::level).toList());
  }

  @Test
  void 스택_필드가_글자면_예외_객체보다_먼저() {
    final List<LogEvent> events =
        parse(
            "{\"msg\":\"x\",\"err\":{\"stack\":\"Error: a\"},"
                + "\"context\":{\"exception\":{\"class\":\"E\",\"message\":\"b\"}}}");

    assertEquals("x\nError: a", events.get(0).message());
  }
}
