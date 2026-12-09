package io.monitor.collector;

import static io.monitor.collector.ParsedLogs.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JvmLogFormatTest {

  @Test
  void Logback_로그와_스택트레이스를_한_건으로_묶는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00.123 [main] ERROR com.example.OrderService - Failed",
            "java.lang.IllegalStateException: boom",
            "\tat com.example.OrderService.create(OrderService.java:10)",
            "2026-12-09 10:00:01.000 [main] INFO  com.example.App - Started");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123Z"),
                "ERROR",
                "com.example.OrderService",
                "Failed\n"
                    + "java.lang.IllegalStateException: boom\n"
                    + "\tat com.example.OrderService.create(OrderService.java:10)"),
            new LogEvent(
                Instant.parse("2026-12-09T01:00:01Z"), "INFO", "com.example.App", "Started")),
        events);
  }

  @Test
  void 날짜_없는_콘솔_기본_형식은_오늘_날짜로_읽는다() {
    final List<LogEvent> events =
        parse("10:00:00,123 [http-nio-8080-exec-1]   ERROR   c.e.OrderService - Failed");

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-09T01:00:00.123Z"), "ERROR", "c.e.OrderService", "Failed")),
        events);
  }

  @Test
  void 한_시간_넘게_미래인_시각은_어제로_본다() {
    final Clock afterMidnight =
        Clock.fixed(Instant.parse("2026-12-08T15:10:00Z"), ParsedLogs.SEOUL);

    final List<LogEvent> events =
        parse(
            afterMidnight,
            "23:59:59.000 [main] INFO a.B - 어제",
            "01:00:00.000 [main] INFO a.B - 50분 뒤");

    assertEquals(Instant.parse("2026-12-08T14:59:59Z"), events.get(0).time());
    assertEquals(Instant.parse("2026-12-08T16:00:00Z"), events.get(1).time());
  }

  @Test
  void Log4j2_FATAL은_ERROR로_보낸다() {
    assertEquals("ERROR", parse("10:00:00.000 [main] FATAL a.B - down").get(0).level());
  }

  @Test
  void Spring_로그에_찍힌_JSON이나_Python_형식_줄은_새_로그로_쪼개지_않는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 요청 본문",
            "{\"message\":\"json 같은 줄\",\"level\":\"error\"}",
            "ERROR:root:python 같은 줄",
            "10:00:00.000 [main] INFO a.B - logback 같은 줄");

    assertEquals(2, events.size());
    assertEquals(
        "요청 본문\n{\"message\":\"json 같은 줄\",\"level\":\"error\"}\nERROR:root:python 같은 줄",
        events.get(0).message());
    assertEquals("a.B", events.get(1).logger());
  }

  @Test
  void 새_파일은_형식을_다시_감지한다() {
    final LogParser parser = new LogParser(ParsedLogs.NOW);
    final List<LogEvent> out = new ArrayList<>();
    parser.add("2026-12-09 10:00:00.123 [main] INFO a.B - 옛 파일", out);
    parser.startNewFile(out);
    parser.add("{\"msg\":\"새 파일\"}", out);
    parser.flush(out);

    assertEquals(List.of("옛 파일", "새 파일"), out.stream().map(LogEvent::message).toList());
    assertEquals("json", out.get(1).logger());
  }

  @Test
  void 고정_전_본문_JSON_줄이_먼저_와도_Spring_로그로_고정한다() {
    final List<LogEvent> events =
        parse(
            "{\"id\":1}",
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 첫 로그",
            "{\"message\":\"본문\"}");

    assertEquals(
        List.of("첫 로그\n{\"message\":\"본문\"}"),
        events.stream().map(LogEvent::message).toList());
  }

  @Test
  void JDK_경고_줄은_형식을_고정하지_않는다() {
    final List<LogEvent> events =
        parse(
            "WARNING: A restricted method in java.lang.System has been called",
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 시작");

    assertEquals(List.of("시작"), events.stream().map(LogEvent::message).toList());
  }

  @Test
  void 다른_계열로_고정돼도_Spring_시작_줄이_세_번_이어지면_JVM으로_돌아온다() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00,123 - app - INFO - python",
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 1",
            "2026-12-03T15:40:06.611+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 2",
            "2026-12-03T15:40:06.612+09:00 ERROR 1 --- [demo-app] [main] c.e.Demo : 3",
            "java.lang.IllegalStateException: boom",
            "2026-12-03T15:40:06.613+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 4");

    assertEquals(
        List.of("python", "1", "2", "3\njava.lang.IllegalStateException: boom", "4"),
        events.stream().map(LogEvent::message).toList());
    assertEquals(
        List.of("INFO", "INFO", "INFO", "ERROR", "INFO"),
        events.stream().map(LogEvent::level).toList());
    assertEquals(
        List.of("app", "c.e.Demo", "c.e.Demo", "c.e.Demo", "c.e.Demo"),
        events.stream().map(LogEvent::logger).toList());
    assertEquals(Instant.parse("2026-12-03T06:40:06.611Z"), events.get(2).time());
  }

  @Test
  void Spring_본문의_JSON_세_줄로_형식이_바뀌어도_로그를_잃지_않는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 본문",
            "{\"message\":\"a\"}",
            "{\"message\":\"b\"}",
            "{\"message\":\"c\"}",
            "2026-12-03T15:40:06.611+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 다음1",
            "2026-12-03T15:40:06.612+09:00 ERROR 1 --- [demo-app] [main] c.e.Demo : 다음2",
            "\tat com.example.Foo.bar(Foo.java:1)",
            "2026-12-03T15:40:06.613+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 다음3");

    assertEquals(
        List.of(
            "본문", "a", "b", "c", "다음1", "다음2\n\tat com.example.Foo.bar(Foo.java:1)", "다음3"),
        events.stream().map(LogEvent::message).toList());
    assertEquals("ERROR", events.get(5).level());
    assertEquals("c.e.Demo", events.get(4).logger());
  }

  @Test
  void 빈_줄만_이어져도_쌓는_양_상한에서_열린_로그에_붙인다() {
    final LogParser parser = new LogParser(ParsedLogs.NOW);
    final List<LogEvent> out = new ArrayList<>();
    parser.add("2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 본문", out);
    parser.add("{\"message\":\"a\"}", out);
    for (int i = 0; i < LogParser.MAX_MESSAGE_CHARS; i++) {
      parser.add("", out);
    }
    parser.add("{\"message\":\"b\"}", out);
    parser.add("{\"message\":\"c\"}", out);
    parser.flush(out);

    assertEquals(1, out.size());
    assertEquals("c.e.Demo", out.get(0).logger());
    assertTrue(out.get(0).message().startsWith("본문\n{\"message\":\"a\"}\n\n"));
  }

  @Test
  void 쉬는_동안_쌓인_후보_줄은_열린_로그에_붙인다() {
    final LogParser parser = new LogParser(ParsedLogs.NOW);
    final List<LogEvent> out = new ArrayList<>();
    parser.add("2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 본문", out);
    parser.add("{\"message\":\"a\"}", out);
    parser.flush(out);

    assertEquals(List.of("본문\n{\"message\":\"a\"}"), out.stream().map(LogEvent::message).toList());
  }

  @Test
  void 완성된_뒤_쌓인_후보_줄은_후보_형식의_로그로_보낸다() {
    final LogParser parser = new LogParser(ParsedLogs.NOW);
    final List<LogEvent> out = new ArrayList<>();
    parser.add("2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 본문", out);
    parser.flush(out);
    parser.add("{\"message\":\"a\",\"level\":\"warn\",\"logger\":\"j\"}", out);
    parser.add("이어지는 줄", out);
    parser.startNewFile(out);

    assertEquals(
        List.of(
            new LogEvent(
                Instant.parse("2026-12-03T06:40:06.610Z"), "INFO", "c.e.Demo", "본문"),
            new LogEvent(ParsedLogs.NOW.instant(), "WARN", "j", "a\n이어지는 줄")),
        out);
  }

  @Test
  void Spring_로그_사이의_JSON_줄_두_개는_형식을_바꾸지_않는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-03T15:40:06.610+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 본문",
            "{\"msg\":\"a\"}",
            "{\"msg\":\"b\"}",
            "2026-12-03T15:40:06.611+09:00  INFO 1 --- [demo-app] [main] c.e.Demo : 다음",
            "{\"msg\":\"c\"}");

    assertEquals(
        List.of("본문\n{\"msg\":\"a\"}\n{\"msg\":\"b\"}", "다음\n{\"msg\":\"c\"}"),
        events.stream().map(LogEvent::message).toList());
  }

  @Test
  void 시각을_읽을_수_없는_줄은_수집기를_멈추지_않고_앞_로그에_붙인다() {
    final List<LogEvent> events =
        parse("10:00:00.000 [main] INFO a.B - ok", "99:99:99.999 [main] INFO a.B - bad");

    assertEquals(
        List.of("ok\n99:99:99.999 [main] INFO a.B - bad"),
        events.stream().map(LogEvent::message).toList());
  }

  @Test
  void Python_스레드_형식의_WARNING_CRITICAL도_새_로그로_읽는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-09 10:00:00,123 [MainThread] INFO app.x - a",
            "2026-12-09 10:00:00,124 [MainThread] WARNING app.x - b",
            "2026-12-09 10:00:00,125 [MainThread] CRITICAL app.x - c");

    assertEquals(
        List.of("INFO", "WARN", "ERROR"), events.stream().map(LogEvent::level).toList());
  }
}
