package io.monitor.collector;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class LogCollector implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LogCollector.class);
  private static final Duration IDLE_DELAY = Duration.ofSeconds(1);

  private final CollectorProperties properties;
  private final LogSender logSender;
  private final LogParser parser = new LogParser();

  LogCollector(final CollectorProperties properties, final LogSender logSender) {
    this.properties = properties;
    this.logSender = logSender;
  }

  @Override
  public void run(final ApplicationArguments args) throws IOException, InterruptedException {
    final Path logFile = Path.of(properties.logFile()).toAbsolutePath().normalize();
    final FileTailer tailer = new FileTailer(logFile, properties.logCharset());
    log.info("수집 시작: {} -> {}", logFile, properties.serverUrl());
    boolean wasIdle = false;
    while (true) {
      final List<String> lines = readLines(tailer);
      final boolean idle = lines.isEmpty();
      final List<LogEvent> completed = parse(lines);
      if (idle && wasIdle) {
        parser.flush(completed);
      }
      if (!completed.isEmpty()) {
        logSender.sendUntilDelivered(completed);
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

  private static List<String> readLines(final FileTailer tailer) {
    try {
      return tailer.readLines();
    } catch (final IOException e) {
      log.warn("로그 파일을 읽지 못했습니다: {}", e.toString());
      return List.of();
    }
  }
}
