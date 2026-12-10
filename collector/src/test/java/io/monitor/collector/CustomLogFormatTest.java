package io.monitor.collector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CustomLogFormatTest {

  private static final String CATASTROPHIC = "regex:(?<message>ok.*|(.*a){20}c)";
  private static final long SMALL_STACK_BYTES = 128 * 1024;
  private static final String SLOW_LINE = "a".repeat(28) + "b";

  private static CustomLogFormat compile(final String format) throws InvalidLogFormatException {
    return CustomLogFormat.compile(format, "app", ParsedLogs.NOW);
  }

  @Test
  void 시간을_넘긴_줄은_맞지_않는_것으로_보고_세_번이면_형식을_멈춘다() throws Exception {
    final CustomLogFormat format = compile(CATASTROPHIC);

    final long started = System.nanoTime();
    assertEquals(LogLine.CONTINUATION, format.read(SLOW_LINE));
    assertEquals(LogLine.CONTINUATION, format.read(SLOW_LINE));
    assertFalse(format.stopped());
    assertEquals(LogLine.CONTINUATION, format.read(SLOW_LINE));
    final long elapsedMillis = (System.nanoTime() - started) / 1_000_000;

    assertTrue(format.stopped());
    assertTrue(elapsedMillis < 2_000, () -> "elapsed " + elapsedMillis);
    assertEquals(LogLine.CONTINUATION, format.read("ok start"));
  }

  @Test
  void 정규식_재귀가_너무_깊으면_맞지_않는_것으로_보고_세_번이면_형식을_멈춘다() throws Exception {
    final CustomLogFormat format = compile("regex:(?<message>(?:a|b)*)");
    final String deepLine = "ab".repeat(1_000);
    final List<LogLine> reads = new ArrayList<>();
    final Thread smallStack =
        new Thread(
            null,
            () -> {
              for (int i = 0; i < CustomLogFormat.TIMEOUTS_TO_STOP; i++) {
                reads.add(format.read(deepLine));
              }
            },
            "small-stack",
            SMALL_STACK_BYTES);

    smallStack.start();
    smallStack.join();

    assertEquals(
        List.of(LogLine.CONTINUATION, LogLine.CONTINUATION, LogLine.CONTINUATION), reads);
    assertTrue(format.stopped());
  }

  @Test
  void 멈춘_형식의_파서는_자동_감지로_돌아가_로그를_잃지_않는다() throws Exception {
    final CustomLogFormat format = compile(CATASTROPHIC);
    final LogParser parser = new LogParser(ParsedLogs.NOW, format);
    final List<LogEvent> out = new ArrayList<>();

    parser.add("ok start", out);
    for (int i = 0; i < CustomLogFormat.TIMEOUTS_TO_STOP; i++) {
      parser.add(SLOW_LINE, out);
    }
    parser.add("2026-12-09T10:00:00.000+09:00 ERROR 1 --- [main] a.B : after stop", out);
    parser.flush(out);

    assertEquals("JVM", parser.formatName());
    assertEquals(2, out.size());
    assertEquals(
        "ok start\n" + String.join("\n", List.of(SLOW_LINE, SLOW_LINE, SLOW_LINE)),
        out.get(0).message());
    assertEquals("after stop", out.get(1).message());
  }

  @Test
  void 지정_형식은_다른_계열로_바꾸지_않고_시작_줄과_버린_줄을_센다() throws Exception {
    final LogParser parser = new LogParser(ParsedLogs.NOW, compile("[{level}] {message}"));
    final List<LogEvent> out = new ArrayList<>();

    parser.add("dropped before any start", out);
    parser.add("", out);
    parser.add("[ERROR] a", out);
    for (int i = 0; i < 5; i++) {
      parser.add("{\"msg\":\"json " + i + "\"}", out);
    }
    parser.startNewFile(out);
    parser.add("[WARN] b", out);
    parser.flush(out);

    assertEquals(CustomLogFormat.NAME, parser.formatName());
    assertEquals(2, out.size());
    assertEquals(6, out.get(0).message().split("\n").length);
    assertEquals(new LogParser.Counts(2, 1), parser.takeCounts());
    assertEquals(new LogParser.Counts(0, 0), parser.takeCounts());
  }
}
