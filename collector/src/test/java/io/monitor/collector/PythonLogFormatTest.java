package io.monitor.collector;

import static io.monitor.collector.ParsedLogs.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PythonLogFormatTest {

  @Test
  void 기본_형식과_traceback을_한_건으로_묶는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00,123 - app.orders - ERROR - Failed to create order",
            "Traceback (most recent call last):",
            "  File \"/app/app/orders.py\", line 42, in create",
            "    total = price / qty",
            "ZeroDivisionError: division by zero",
            "2026-12-09 10:00:01,000 - app.orders - WARNING - retry");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123Z"),
                "ERROR",
                "app.orders",
                "Failed to create order\n"
                    + "Traceback (most recent call last):\n"
                    + "  File \"/app/app/orders.py\", line 42, in create\n"
                    + "    total = price / qty\n"
                    + "ZeroDivisionError: division by zero"),
            new LogEvent(Instant.parse("2026-12-09T01:00:01Z"), "WARN", "app.orders", "retry")),
        events);
  }

  @Test
  void 시각_뒤에_등급이_오는_변형() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00,123 [WARNING] app.db: slow query",
            "2026-12-09 10:00:00 INFO [app.web] started",
            "2026-12-09T10:00:00.5 | CRITICAL | disk full",
            "2026-12-09 10:00:00,123 DEBUG app.cache - miss");

    assertEquals(
        List.of(
            new LogEvent(Instant.parse("2026-12-09T01:00:00.123Z"), "WARN", "app.db", "slow query"),
            new LogEvent(Instant.parse("2026-12-09T01:00:00Z"), "INFO", "app.web", "started"),
            new LogEvent(Instant.parse("2026-12-09T01:00:00.5Z"), "ERROR", "root", "disk full"),
            new LogEvent(Instant.parse("2026-12-09T01:00:00.123Z"), "DEBUG", "app.cache", "miss")),
        events);
  }

  @Test
  void basicConfig_기본_형식은_읽은_시각을_쓴다() {
    final List<LogEvent> events = parse("ERROR:root:Failed", "WARNING:app.x:slow");

    assertEquals(
        List.of(
            new LogEvent(ParsedLogs.NOW.instant(), "ERROR", "root", "Failed"),
            new LogEvent(ParsedLogs.NOW.instant(), "WARN", "app.x", "slow")),
        events);
  }

  @Test
  void uvicorn_기본_형식() {
    final List<LogEvent> events =
        parse(
            "ERROR:    Exception in ASGI application",
            "Traceback (most recent call last):",
            "  File \"/app/main.py\", line 3, in app",
            "ValueError: bad",
            "INFO:     127.0.0.1:5000 - \"GET / HTTP/1.1\" 200 OK");

    assertEquals(2, events.size());
    assertEquals("uvicorn", events.get(0).logger());
    assertEquals("ERROR", events.get(0).level());
    assertEquals(
        "Exception in ASGI application\n"
            + "Traceback (most recent call last):\n"
            + "  File \"/app/main.py\", line 3, in app\n"
            + "ValueError: bad",
        events.get(0).message());
    assertEquals("INFO", events.get(1).level());
  }

  @Test
  void gunicorn_형식은_오프셋을_반영한다() {
    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T10:00:00Z"), "ERROR", "gunicorn", "Worker failed")),
        parse("[2026-12-09 10:00:00 +0000] [123] [ERROR] Worker failed"));
  }
  @Test
  void 점_없는_단어는_로거로_보지_않는다() {
    assertEquals(
        List.of(
            new LogEvent(Instant.parse("2026-12-09T01:00:00Z"), "ERROR", "root", "Failed: x")),
        parse("2026-12-09 10:00:00 ERROR Failed: x"));
  }

  @Test
  void uvicorn_정렬_간격일_때만_새_로그로_본다() {
    final List<LogEvent> events =
        parse(
            "WARNING:  slow",
            "CRITICAL: down",
            "ERROR:    boom",
            "ERROR:  relation \"x\" does not exist",
            "ERROR: plain");

    assertEquals(
        List.of(
            "slow",
            "down",
            "boom\nERROR:  relation \"x\" does not exist\nERROR: plain"),
        events.stream().map(LogEvent::message).toList());
  }

  @Test
  void 시각을_읽을_수_없는_줄은_수집기를_멈추지_않는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00,123 - app.x - INFO - ok",
            "2026-12-09 99:00:00,000 - app.x - INFO - bad");

    assertEquals(
        List.of("ok\n2026-12-09 99:00:00,000 - app.x - INFO - bad"),
        events.stream().map(LogEvent::message).toList());
  }
}
