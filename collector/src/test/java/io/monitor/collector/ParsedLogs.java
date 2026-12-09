package io.monitor.collector;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

final class ParsedLogs {

  static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
  static final Clock NOW = Clock.fixed(Instant.parse("2026-12-09T01:30:00Z"), SEOUL);

  private ParsedLogs() {}

  static List<LogEvent> parse(final String... lines) {
    return parse(NOW, lines);
  }

  static List<LogEvent> parse(final Clock clock, final String... lines) {
    final LogParser parser = new LogParser(clock);
    final List<LogEvent> out = new ArrayList<>();
    for (final String line : lines) {
      parser.add(line, out);
    }
    parser.flush(out);
    return out;
  }
}
