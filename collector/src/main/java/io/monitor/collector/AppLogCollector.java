package io.monitor.collector;

import java.io.IOException;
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
  private final LogParser parser = new LogParser();
  private long closedFiles;

  AppLogCollector(
      final AppLog appLog,
      final FileTailer tailer,
      final LogSender logSender,
      final AppStatusTracker tracker) {
    this.appLog = appLog;
    this.app = appLog.app();
    this.tailer = tailer;
    this.logSender = logSender;
    this.tracker = tracker;
  }

  @Override
  public Void call() throws InterruptedException {
    Thread.currentThread().setName(app);
    boolean wasIdle = false;
    while (true) {
      final List<String> lines = readLines();
      final boolean idle = lines.isEmpty();
      final List<LogEvent> completed = parse(lines);
      if (tailer.closedFiles() != closedFiles) {
        closedFiles = tailer.closedFiles();
        parser.startNewFile(completed);
      }
      if (idle && wasIdle) {
        parser.flush(completed);
      }
      if (!completed.isEmpty()) {
        logSender.sendUntilDelivered(app, completed);
      }
      if (idle) {
        Thread.sleep(IDLE_DELAY);
      }
      wasIdle = idle;
    }
  }

  private List<LogEvent> parse(final List<String> lines) {
    final List<LogEvent> completed = new ArrayList<>();
    for (final String line : lines) {
      parser.add(line, completed);
    }
    return completed;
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
