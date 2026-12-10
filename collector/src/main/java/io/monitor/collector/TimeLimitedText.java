package io.monitor.collector;

import java.time.Duration;

final class TimeLimitedText implements CharSequence {

  private static final int CHECK_EVERY_READS = 256;

  private final String text;
  private final long deadlineNanos;
  private int readsUntilCheck = CHECK_EVERY_READS;

  TimeLimitedText(final String text, final Duration limit) {
    this.text = text;
    this.deadlineNanos = System.nanoTime() + limit.toNanos();
  }

  @Override
  public char charAt(final int index) {
    readsUntilCheck--;
    if (readsUntilCheck <= 0) {
      readsUntilCheck = CHECK_EVERY_READS;
      if (System.nanoTime() - deadlineNanos > 0) {
        throw new TimedOut();
      }
    }
    return text.charAt(index);
  }

  @Override
  public int length() {
    return text.length();
  }

  @Override
  public CharSequence subSequence(final int start, final int end) {
    return text.substring(start, end);
  }

  @Override
  public String toString() {
    return text;
  }

  static final class TimedOut extends RuntimeException {

    private TimedOut() {
      super(null, null, false, false);
    }
  }
}
