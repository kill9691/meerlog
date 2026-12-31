package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class LogParserPositionTest {

  private static final String JVM = "2026-12-09T10:00:00.000+09:00  INFO 1 --- [main] a.B : ";
  private static final String JSON =
      "{\"time\":\"2026-12-09T10:00:00Z\",\"level\":\"info\",\"message\":\"m\"}";

  private final LogParser parser = new LogParser();
  private final List<LogEvent> completed = new ArrayList<>();

  @Test
  void 열린_로그의_시작_위치를_알려주고_내보내면_비운다() {
    assertEquals(OptionalLong.empty(), parser.unsentFrom());
    add(JVM + "one", 0);
    add("  continued", 10);
    assertEquals(OptionalLong.of(0), parser.unsentFrom());
    add(JVM + "two", 20);
    assertEquals(OptionalLong.of(20), parser.unsentFrom());
    parser.flush(completed);
    assertEquals(OptionalLong.empty(), parser.unsentFrom());
    assertEquals(2, completed.size());
  }

  @Test
  void 형식이_바뀌어_다시_읽은_줄도_제_위치를_쓴다() {
    add(JVM + "one", 0);
    add(JSON, 10);
    add(JSON, 20);
    assertEquals(OptionalLong.of(0), parser.unsentFrom());
    add(JSON, 30);
    assertEquals(OptionalLong.of(30), parser.unsentFrom());
    assertEquals(3, completed.size());
  }

  private void add(final String text, final long start) {
    parser.add(new FileTailer.Line(text, start), completed);
  }
}
