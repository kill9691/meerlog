package io.monitor.server.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class NotificationRateLimiterTest {

  private static final Instant START = Instant.parse("2026-12-09T00:00:00Z");

  private final MutableClock clock = new MutableClock();
  private final NotificationRateLimiter limiter = new NotificationRateLimiter(clock);

  @Test
  void 채널마다_1분에_10건까지_보내고_넘친_건수는_다음_전송에_알려준다() {
    for (int i = 0; i < 10; i++) {
      assertEquals(new NotificationRateLimiter.Decision(true, 0), limiter.acquire(1));
    }
    assertEquals(new NotificationRateLimiter.Decision(false, 1), limiter.acquire(1));
    assertEquals(new NotificationRateLimiter.Decision(false, 2), limiter.acquire(1));
    assertEquals(new NotificationRateLimiter.Decision(true, 0), limiter.acquire(2));
    clock.advance(Duration.ofSeconds(59));
    assertEquals(new NotificationRateLimiter.Decision(false, 3), limiter.acquire(1));
    clock.advance(Duration.ofSeconds(1));
    assertEquals(new NotificationRateLimiter.Decision(true, 3), limiter.acquire(1));
    assertEquals(new NotificationRateLimiter.Decision(true, 0), limiter.acquire(1));
  }

  private static final class MutableClock extends Clock {

    private Instant now = START;

    void advance(final Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(final ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
