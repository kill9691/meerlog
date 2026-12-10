package io.monitor.collector;

import io.monitor.collector.Heartbeat.LogFormatStatus;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class AppLogFormats {

  static final long AUTO_VERSION = 0;

  private static final Logger log = LoggerFactory.getLogger(AppLogFormats.class);

  private final Clock clock;
  private final Map<String, Entry> entries = new ConcurrentHashMap<>();
  private final AtomicLong versions = new AtomicLong(AUTO_VERSION);
  private final CountDownLatch firstResponse = new CountDownLatch(1);

  record Selection(long version, Optional<CustomLogFormat> format) {}

  private record Entry(String text, Optional<CustomLogFormat> format, long version) {}

  AppLogFormats() {
    this(Clock.systemDefaultZone());
  }

  AppLogFormats(final Clock clock) {
    this.clock = clock;
  }

  void awaitFirstResponse() throws InterruptedException {
    firstResponse.await();
  }

  void responded() {
    firstResponse.countDown();
  }

  boolean hasResponded() {
    return firstResponse.getCount() == 0;
  }

  synchronized void apply(final Map<String, String> formatByApp) {
    formatByApp.forEach(this::applyOne);
    entries.keySet().stream()
        .filter(app -> !formatByApp.containsKey(app))
        .toList()
        .forEach(this::remove);
  }

  Selection select(final String app) {
    final Entry entry = entries.get(app);
    if (entry == null) {
      return new Selection(AUTO_VERSION, Optional.empty());
    }
    return new Selection(entry.version(), entry.format());
  }

  LogFormatStatus status(final String app) {
    final Entry entry = entries.get(app);
    if (entry == null) {
      return LogFormatStatus.AUTO;
    }
    if (entry.format().isEmpty() || entry.format().get().stopped()) {
      return LogFormatStatus.INVALID;
    }
    return LogFormatStatus.APPLIED;
  }

  private void applyOne(final String app, final String text) {
    final Entry existing = entries.get(app);
    if (existing != null && existing.text().equals(text)) {
      return;
    }
    entries.put(app, new Entry(text, compile(app, text), versions.incrementAndGet()));
  }

  private Optional<CustomLogFormat> compile(final String app, final String text) {
    try {
      final CustomLogFormat format = CustomLogFormat.compile(text, app, clock);
      log.info("{} 앱 로그 형식을 적용합니다: {}", app, text);
      return Optional.of(format);
    } catch (final InvalidLogFormatException e) {
      log.warn("{} 앱 로그 형식이 올바르지 않아 자동 감지로 읽습니다: {}", app, e.getMessage());
      return Optional.empty();
    }
  }

  private void remove(final String app) {
    entries.remove(app);
    log.info("{} 앱 로그 형식이 없어져 자동 감지로 읽습니다", app);
  }
}
