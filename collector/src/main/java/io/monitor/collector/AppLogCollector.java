package io.monitor.collector;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class AppLogCollector implements Callable<Void> {

  private static final Logger log = LoggerFactory.getLogger(AppLogCollector.class);
  private static final Duration IDLE_DELAY = Duration.ofSeconds(1);

  private final AppLog appLog;
  private final String app;
  private final FileTailer tailer;
  private final LogSender logSender;
  private final AppStatusTracker tracker;
  private final AppLogFormats logFormats;
  private final Clock clock;
  private LogParser parser;
  private long formatVersion;
  private long closedFiles;

  AppLogCollector(
      final AppLog appLog,
      final FileTailer tailer,
      final LogSender logSender,
      final AppStatusTracker tracker,
      final AppLogFormats logFormats) {
    this(appLog, tailer, logSender, tracker, logFormats, Clock.systemDefaultZone());
  }

  AppLogCollector(
      final AppLog appLog,
      final FileTailer tailer,
      final LogSender logSender,
      final AppStatusTracker tracker,
      final AppLogFormats logFormats,
      final Clock clock) {
    this.appLog = appLog;
    this.app = appLog.app();
    this.tailer = tailer;
    this.logSender = logSender;
    this.tracker = tracker;
    this.logFormats = logFormats;
    this.clock = clock;
  }

  @Override
  public Void call() throws InterruptedException {
    Thread.currentThread().setName(app);
    logFormats.awaitFirstResponse();
    useFormat(logFormats.select(app));
    boolean wasIdle = false;
    while (true) {
      final List<LogEvent> completed = new ArrayList<>();
      switchFormatIfChanged(completed);
      final List<String> lines = readLines();
      final boolean idle = lines.isEmpty();
      parse(lines, completed);
      if (tailer.closedFiles() != closedFiles) {
        closedFiles = tailer.closedFiles();
        parser.startNewFile(completed);
      }
      if (idle && wasIdle) {
        parser.flush(completed);
      }
      tracker.parsed(appLog, parser.formatName(), parser.takeCounts());
      if (!completed.isEmpty()) {
        logSender.sendUntilDelivered(app, completed);
      }
      if (idle) {
        Thread.sleep(IDLE_DELAY);
      }
      wasIdle = idle;
    }
  }

  private void switchFormatIfChanged(final List<LogEvent> completed) {
    final AppLogFormats.Selection selection = logFormats.select(app);
    if (selection.version() != formatVersion) {
      parser.flush(completed);
      useFormat(selection);
    }
  }

  private void useFormat(final AppLogFormats.Selection selection) {
    formatVersion = selection.version();
    parser =
        selection
            .format()
            .map(format -> new LogParser(clock, format))
            .orElseGet(() -> new LogParser(clock));
  }

  private void parse(final List<String> lines, final List<LogEvent> completed) {
    for (final String line : lines) {
      parser.add(line, completed);
    }
  }

  private List<String> readLines() {
    try {
      final List<String> lines = tailer.readLines();
      tracker.readSucceeded(appLog);
      if (!lines.isEmpty()) {
        tracker.linesRead(app);
      }
      return lines;
    } catch (final IOException e) {
      log.warn("로그 파일을 읽지 못했습니다: {}", e.toString());
      tracker.readFailed(appLog);
      return List.of();
    }
  }
}
