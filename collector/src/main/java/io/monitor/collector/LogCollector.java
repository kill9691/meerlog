package io.monitor.collector;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class LogCollector implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LogCollector.class);
  private static final long FIND_INTERVAL_SECONDS = 1;

  private final CollectorProperties properties;
  private final LogSender logSender;
  private final AppStatusTracker tracker;
  private final AppLogFormats logFormats;
  private final ReadPositions positions;
  private final Set<AppLog> collecting = new HashSet<>();
  private final ExecutorCompletionService<Void> running =
      new ExecutorCompletionService<>(
          Executors.newThreadPerTaskExecutor(Thread.ofPlatform().daemon().factory()));

  LogCollector(
      final CollectorProperties properties,
      final LogSender logSender,
      final AppStatusTracker tracker,
      final AppLogFormats logFormats,
      final ReadPositions positions) {
    this.properties = properties;
    this.logSender = logSender;
    this.tracker = tracker;
    this.logFormats = logFormats;
    this.positions = positions;
  }

  @Override
  public void run(final ApplicationArguments args)
      throws IOException, InterruptedException, ExecutionException {
    final Path logDir = properties.logDirPath();
    log.info("로그 폴더: {}, 서버: {}", logDir, properties.serverUrl());
    for (final AppLog appLog : AppLog.findAll(logDir)) {
      start(appLog, resumeOr(FileTailer::fromEnd, appLog));
    }
    while (true) {
      stopIfAnyFailed();
      startNewLogs(logDir);
    }
  }

  private void stopIfAnyFailed() throws InterruptedException, ExecutionException {
    final Future<Void> stopped = running.poll(FIND_INTERVAL_SECONDS, TimeUnit.SECONDS);
    if (stopped != null) {
      stopped.get();
    }
  }

  private void startNewLogs(final Path logDir) {
    for (final AppLog appLog : findAll(logDir)) {
      if (!collecting.contains(appLog)) {
        startNew(appLog);
      }
    }
  }

  private void startNew(final AppLog appLog) {
    try {
      start(appLog, resumeOr(FileTailer::fromStart, appLog));
    } catch (final IOException e) {
      log.warn("로그 파일을 열지 못해 다시 시도합니다: {}", e.toString());
    }
  }

  private FileTailer resumeOr(final TailerFactory whenNotSaved, final AppLog appLog)
      throws IOException {
    final Optional<ReadPosition> saved = positions.load(appLog);
    if (saved.isPresent()) {
      return FileTailer.resume(appLog.file(), properties.logCharset(), saved.get());
    }
    return whenNotSaved.create(appLog.file(), properties.logCharset());
  }

  private void start(final AppLog appLog, final FileTailer tailer) {
    collecting.add(appLog);
    running.submit(new AppLogCollector(appLog, tailer, logSender, tracker, logFormats, positions));
    log.info("수집 시작: {} ({})", appLog.app(), appLog.file());
  }

  private interface TailerFactory {
    FileTailer create(Path path, Charset charset) throws IOException;
  }

  private static List<AppLog> findAll(final Path logDir) {
    try {
      return AppLog.findAll(logDir);
    } catch (final IOException e) {
      log.warn("로그 폴더를 읽지 못했습니다: {}", e.toString());
      return List.of();
    }
  }
}
