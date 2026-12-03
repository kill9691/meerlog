package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogParserTest {

  private static List<LogEvent> parse(final String... lines) {
    final LogParser parser = new LogParser();
    final List<LogEvent> out = new ArrayList<>();
    for (final String line : lines) {
      parser.add(line, out);
    }
    parser.flush(out);
    return out;
  }

  @Test
  void 스택트레이스를_로그_한_건으로_묶는다() {
    final List<LogEvent> events =
        parse(
            "2026-12-03T15:40:06.610+09:00 ERROR 20616 --- [demo-app] [nio-8080-exec-1]"
                + " c.example.demo.DemoController            : NPE 발생",
            "",
            "java.lang.NullPointerException: s is null",
            "\tat com.example.demo.DemoController.npe(DemoController.java:28)",
            "2026-12-03T15:40:07.000+09:00  INFO 20616 --- [demo-app] [           main]"
                + " c.example.demo.DemoController            : ok");

    assertEquals(2, events.size());
    assertEquals(
        new LogEvent(
            Instant.parse("2026-12-03T06:40:06.610Z"),
            "ERROR",
            "c.example.demo.DemoController",
            "NPE 발생\n\n"
                + "java.lang.NullPointerException: s is null\n"
                + "\tat com.example.demo.DemoController.npe(DemoController.java:28)"),
        events.get(0));
    assertEquals("INFO", events.get(1).level());
  }

  @Test
  void 대괄호가_들어간_톰캣_로거() {
    final List<LogEvent> events =
        parse(
            "2026-12-03T15:40:06.610+09:00 ERROR 1 --- [demo-app] [nio-8080-exec-5]"
                + " o.a.c.c.C.[.[.[/].[dispatcherServlet]    : Servlet.service() for servlet [x] :"
                + " boom");

    assertEquals("o.a.c.c.C.[.[.[/].[dispatcherServlet]", events.get(0).logger());
    assertEquals("Servlet.service() for servlet [x] : boom", events.get(0).message());
  }

  @Test
  void 시작_전에_쓰이던_스택트레이스_조각은_버린다() {
    assertEquals(List.of(), parse("\tat com.example.Foo.bar(Foo.java:1)"));
  }
}
