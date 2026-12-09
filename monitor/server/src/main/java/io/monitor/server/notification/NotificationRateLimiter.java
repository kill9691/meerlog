package io.monitor.server.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NotificationRateLimiter {

  private static final int MAX_PER_WINDOW = 10;
  private static final Duration WINDOW = Duration.ofMinutes(1);

  private final Clock clock;
  private final Map<Long, Window> windows = new HashMap<>();

  public NotificationRateLimiter(final Clock clock) {
    this.clock = clock;
  }

  public synchronized Decision acquire(final long channelId) {
    final Instant now = clock.instant();
    final Window window = windows.computeIfAbsent(channelId, id -> new Window());
    while (!window.sentAt.isEmpty() && !window.sentAt.peekFirst().isAfter(now.minus(WINDOW))) {
      window.sentAt.removeFirst();
    }
    if (window.sentAt.size() >= MAX_PER_WINDOW) {
      window.skipped++;
      return new Decision(false, window.skipped);
    }
    window.sentAt.addLast(now);
    final long skipped = window.skipped;
    window.skipped = 0;
    return new Decision(true, skipped);
  }

  public record Decision(boolean allowed, long skipped) {}

  private static final class Window {

    private final Deque<Instant> sentAt = new ArrayDeque<>();
    private long skipped;
  }
}
