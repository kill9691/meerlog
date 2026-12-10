package io.monitor.server.logformat;

record DeadlineCharSequence(String text, long deadlineNanos) implements CharSequence {

  @Override
  public int length() {
    return text.length();
  }

  @Override
  public char charAt(final int index) {
    if (System.nanoTime() - deadlineNanos > 0) {
      throw new LogFormatTimeoutException();
    }
    return text.charAt(index);
  }

  @Override
  public CharSequence subSequence(final int start, final int end) {
    return text.subSequence(start, end);
  }

  @Override
  public String toString() {
    return text;
  }
}
