package io.monitor.collector;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class LogParser {

  static final int MAX_MESSAGE_CHARS = 100_000;

  private static final Logger log = LoggerFactory.getLogger(LogParser.class);
  private static final int FORMAT_SWITCH_STARTS = 3;

  private final List<LogFormat> formats;
  private final List<FileTailer.Line> pendingLines = new ArrayList<>();
  private LogFormat format;
  private LogFormat switchCandidate;
  private int switchCandidateStarts;
  private int pendingChars;
  private boolean unreadableLineReported;
  private Instant time;
  private String level;
  private String logger;
  private StringBuilder openMessage;
  private boolean unknownFormatReported;
  private boolean ignoredLineReported;
  private CustomLogFormat custom;
  private int starts;
  private long lineStart;
  private long openStart;
  private int dropped;

  record Counts(int starts, int dropped) {}

  LogParser() {
    this(Clock.systemDefaultZone());
  }

  LogParser(final Clock clock) {
    this.formats =
        List.of(
            new JvmLogFormat(clock),
            new PythonLogFormat(clock),
            new PhpLogFormat(clock),
            new JsonLogFormat(clock));
  }

  LogParser(final Clock clock, final CustomLogFormat custom) {
    this(clock);
    this.custom = custom;
    this.format = custom;
  }

  String formatName() {
    if (format == null) {
      return null;
    }
    return format.name();
  }

  Counts takeCounts() {
    final Counts counts = new Counts(starts, dropped);
    starts = 0;
    dropped = 0;
    return counts;
  }

  /** 아직 내보내지 않은 로그가 시작된 파일 위치. 모두 내보냈으면 비어 있다. */
  OptionalLong unsentFrom() {
    if (openMessage != null) {
      return OptionalLong.of(openStart);
    }
    if (!pendingLines.isEmpty()) {
      return OptionalLong.of(pendingLines.getFirst().start());
    }
    return OptionalLong.empty();
  }

  void add(final FileTailer.Line line, final List<LogEvent> completed) {
    lineStart = line.start();
    add(line.text(), completed);
  }

  void add(final String line, final List<LogEvent> completed) {
    if (custom != null) {
      addCustom(line, completed);
      return;
    }
    if (format == null) {
      handle(detect(line), line, completed);
      return;
    }
    final LogLine read = readSafely(format, line);
    if (read instanceof LogLine.Continuation) {
      addContinuationOrCandidate(line, completed);
    } else {
      resolvePending(completed);
      handle(read, line, completed);
    }
  }

  void flush(final List<LogEvent> completed) {
    resolvePending(completed);
    completeOpen(completed);
  }

  void startNewFile(final List<LogEvent> completed) {
    flush(completed);
    format = custom;
  }

  private void addCustom(final String line, final List<LogEvent> completed) {
    if (custom.stopped()) {
      custom = null;
      format = null;
      add(line, completed);
      return;
    }
    handle(readSafely(custom, line), line, completed);
  }

  private void addContinuationOrCandidate(final String line, final List<LogEvent> completed) {
    final Optional<LogFormat> candidate = otherFormatStartingAt(line);
    if (candidate.isPresent()) {
      addCandidateStart(candidate.get(), line, completed);
    } else if (pendingLines.isEmpty()) {
      continueOrReport(line);
    } else {
      addPending(line);
    }
    if (pendingChars >= MAX_MESSAGE_CHARS) {
      resolvePending(completed);
    }
  }

  private Optional<LogFormat> otherFormatStartingAt(final String line) {
    for (final LogFormat candidate : formats) {
      if (candidate != format && readSafely(candidate, line) instanceof LogLine.Start) {
        return Optional.of(candidate);
      }
    }
    return Optional.empty();
  }

  private void addCandidateStart(
      final LogFormat candidate, final String line, final List<LogEvent> completed) {
    if (candidate != switchCandidate) {
      resolvePending(completed);
      switchCandidate = candidate;
    }
    switchCandidateStarts++;
    addPending(line);
    if (switchCandidateStarts >= FORMAT_SWITCH_STARTS) {
      switchTo(candidate, completed);
    }
  }

  private void addPending(final String line) {
    pendingLines.add(new FileTailer.Line(line, lineStart));
    pendingChars += line.length() + 1;
  }

  private void switchTo(final LogFormat candidate, final List<LogEvent> completed) {
    final List<FileTailer.Line> lines = takePending();
    fix(candidate);
    replay(candidate, lines, completed);
  }

  private void resolvePending(final List<LogEvent> completed) {
    if (pendingLines.isEmpty()) {
      return;
    }
    final LogFormat candidate = switchCandidate;
    final List<FileTailer.Line> lines = takePending();
    if (openMessage == null) {
      replay(candidate, lines, completed);
    } else {
      lines.forEach(line -> appendContinuation(line.text()));
    }
  }

  private List<FileTailer.Line> takePending() {
    final List<FileTailer.Line> lines = new ArrayList<>(pendingLines);
    pendingLines.clear();
    pendingChars = 0;
    switchCandidate = null;
    switchCandidateStarts = 0;
    return lines;
  }

  private void replay(
      final LogFormat candidate,
      final List<FileTailer.Line> lines,
      final List<LogEvent> completed) {
    final long currentLineStart = lineStart;
    for (final FileTailer.Line line : lines) {
      lineStart = line.start();
      handle(readSafely(candidate, line.text()), line.text(), completed);
    }
    lineStart = currentLineStart;
  }

  private void handle(final LogLine read, final String line, final List<LogEvent> completed) {
    switch (read) {
      case LogLine.Start start -> open(start, completed);
      case LogLine.Ignored _ -> skip(line, completed);
      case LogLine.Continuation _ -> continueOrReport(line);
    }
  }

  private LogLine detect(final String line) {
    for (final LogFormat candidate : formats) {
      final LogLine read = readSafely(candidate, line);
      if (read instanceof LogLine.Start) {
        fix(candidate);
        return read;
      }
    }
    return LogLine.CONTINUATION;
  }

  private void fix(final LogFormat candidate) {
    format = candidate;
    log.info("로그 형식을 {}(으)로 읽습니다", candidate.name());
  }

  private LogLine readSafely(final LogFormat candidate, final String line) {
    try {
      return candidate.read(line);
    } catch (final RuntimeException e) {
      if (!unreadableLineReported) {
        unreadableLineReported = true;
        log.warn("읽지 못한 줄은 앞 로그에 붙입니다: {} ({})", line, e.toString());
      }
      return LogLine.CONTINUATION;
    }
  }

  private void open(final LogLine.Start start, final List<LogEvent> completed) {
    completeOpen(completed);
    starts++;
    time = start.time();
    level = start.level();
    logger = start.logger();
    openStart = lineStart;
    openMessage = new StringBuilder(start.message());
  }

  private void completeOpen(final List<LogEvent> completed) {
    if (openMessage != null) {
      completed.add(new LogEvent(time, level, logger, openMessage.toString()));
      openMessage = null;
    }
  }

  private void skip(final String line, final List<LogEvent> completed) {
    completeOpen(completed);
    if (!ignoredLineReported) {
      ignoredLineReported = true;
      log.warn("메시지가 없는 로그는 건너뜁니다: {}", line);
    }
  }

  private void continueOrReport(final String line) {
    if (openMessage != null) {
      appendContinuation(line);
    } else {
      reportUnknownFormatOnce(line);
    }
  }

  private void appendContinuation(final String line) {
    if (openMessage.length() + line.length() < MAX_MESSAGE_CHARS) {
      openMessage.append('\n').append(line);
    }
  }

  private void reportUnknownFormatOnce(final String line) {
    if (line.isBlank()) {
      return;
    }
    dropped++;
    if (!unknownFormatReported) {
      unknownFormatReported = true;
      log.warn("로그 형식이 맞지 않는 줄은 건너뜁니다: {}", line);
    }
  }
}
