package com.example.demo;

import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnBooleanProperty("demo.auto-log")
class AutoLogger {

  private static final Logger log = LoggerFactory.getLogger(AutoLogger.class);
  private static final int INTERVAL_MILLIS = 10_000;
  private static final int MAX_LOGS_PER_INTERVAL = 3;

  @Scheduled(fixedRate = INTERVAL_MILLIS)
  void logRandomly() {
    final ThreadLocalRandom random = ThreadLocalRandom.current();
    final int count = random.nextInt(MAX_LOGS_PER_INTERVAL + 1);
    for (int i = 0; i < count; i++) {
      logOne(random.nextInt(100));
    }
  }

  private static void logOne(final int percent) {
    if (percent < 5) {
      log.error("Order failed", new IllegalStateException("Out of stock"));
    } else if (percent < 20) {
      log.warn("Slow response: {}ms", 1000 + percent * 10);
    } else if (percent < 45) {
      log.debug("Cache lookup: key={}", percent);
    } else {
      log.info("Order loaded: {}", percent);
    }
  }
}
