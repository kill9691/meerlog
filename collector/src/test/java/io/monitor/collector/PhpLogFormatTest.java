package io.monitor.collector;

import static io.monitor.collector.ParsedLogs.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PhpLogFormatTest {

  @Test
  void Monolog_기본_형식은_시간대가_있는_시각과_채널() {
    final List<LogEvent> events =
        parse(
            "[2026-12-09T10:00:00.123456+09:00] app.ERROR: Order failed {\"id\":1} []",
            "[2026-12-09T10:00:01+00:00] security.NOTICE: Login [] []");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123456Z"),
                "ERROR",
                "app",
                "Order failed {\"id\":1} []"),
            new LogEvent(Instant.parse("2026-12-09T10:00:01Z"), "INFO", "security", "Login [] []")),
        events);
  }

  @Test
  void Laravel_형식은_수집기_시간대와_스택트레이스를_한_로그로() {
    final List<LogEvent> events =
        parse(
            "[2026-12-09 10:00:00] local.ERROR: boom {\"exception\":\"[object]"
                + " (RuntimeException(code: 0): boom at /app/app/Http/Foo.php:12)",
            "[stacktrace]",
            "#0 /app/vendor/laravel/framework/src/Illuminate/Routing/Route.php(205):"
                + " App\\\\Http\\\\Foo->bar()",
            "#1 {main}",
            "\"} ",
            "[2026-12-09 10:00:01] local.EMERGENCY: down");

    assertEquals(2, events.size());
    assertEquals(
        new LogEvent(
            Instant.parse("2026-12-09T01:00:00Z"),
            "ERROR",
            "local",
            "boom {\"exception\":\"[object] (RuntimeException(code: 0): boom at"
                + " /app/app/Http/Foo.php:12)\n"
                + "[stacktrace]\n"
                + "#0 /app/vendor/laravel/framework/src/Illuminate/Routing/Route.php(205):"
                + " App\\\\Http\\\\Foo->bar()\n"
                + "#1 {main}\n"
                + "\"} "),
        events.get(0));
    assertEquals("ERROR", events.get(1).level());
  }

  @Test
  void error_log는_오류_종류로_등급을_정하고_시간대_ID를_쓴다() {
    final List<LogEvent> events =
        parse(
            "[09-Dec-2026 01:00:00 UTC] PHP Fatal error:  Uncaught RuntimeException: boom in"
                + " /app/index.php:5",
            "Stack trace:",
            "#0 {main}",
            "  thrown in /app/index.php on line 5",
            "[09-Dec-2026 10:00:00 Asia/Seoul] PHP Warning:  Undefined variable $x in /a.php"
                + " on line 3",
            "[09-Dec-2026 10:00:00 Asia/Seoul] PHP Notice:  n",
            "[09-Dec-2026 10:00:00 Asia/Seoul] PHP Deprecated:  d",
            "[09-Dec-2026 10:00:00 Asia/Seoul] PHP Strict Standards:  s",
            "[09-Dec-2026 10:00:00 Asia/Seoul] PHP Parse error:  p",
            "[09-Dec-2026 10:00:00 Nowhere/Unknown] direct error_log() call");

    assertEquals(
        new LogEvent(
            Instant.parse("2026-12-09T01:00:00Z"),
            "ERROR",
            "php",
            "Uncaught RuntimeException: boom in /app/index.php:5\n"
                + "Stack trace:\n"
                + "#0 {main}\n"
                + "  thrown in /app/index.php on line 5"),
        events.get(0));
    assertEquals(
        List.of("ERROR", "WARN", "INFO", "WARN", "WARN", "ERROR", "INFO"),
        events.stream().map(LogEvent::level).toList());
    assertEquals("Undefined variable $x in /a.php on line 3", events.get(1).message());
    assertEquals(Instant.parse("2026-12-09T01:00:00Z"), events.get(1).time());
    assertEquals(Instant.parse("2026-12-09T01:00:00Z"), events.get(6).time());
    assertEquals("direct error_log() call", events.get(6).message());
  }

  @Test
  void gunicorn_줄은_계속_PYTHON으로_읽는다() {
    final LogParser parser = new LogParser(ParsedLogs.NOW);
    final List<LogEvent> out = new ArrayList<>();
    parser.add("[2026-12-09 14:00:00 +0900] [12] [INFO] Booting worker", out);

    assertEquals("PYTHON", parser.formatName());
  }

  @Test
  void PHP_파일에_섞인_다른_줄은_앞_로그에_붙인다() {
    final List<LogEvent> events =
        parse(
            "[2026-12-09 10:00:00] local.INFO: a",
            "{\"msg\":\"json in message\"}",
            "[previous exception] [object] (Exception(code: 0): inner at /a.php:1)");

    assertEquals(
        List.of(
            "a\n{\"msg\":\"json in message\"}\n"
                + "[previous exception] [object] (Exception(code: 0): inner at /a.php:1)"),
        events.stream().map(LogEvent::message).toList());
  }
}
