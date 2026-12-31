package io.monitor.collector;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 다음에 읽을 위치와, 같은 파일인지 확인할 파일 앞부분의 해시. */
record ReadPosition(long offset, String headHash) {

  private static final Pattern SAVED = Pattern.compile("(\\d{1,18}) ([0-9a-f]{64})\\s*");

  String toText() {
    return offset + " " + headHash + "\n";
  }

  static ReadPosition parse(final String text) {
    final Matcher saved = SAVED.matcher(text);
    if (!saved.matches()) {
      throw new IllegalArgumentException("읽은 위치 형식이 아닙니다");
    }
    return new ReadPosition(Long.parseLong(saved.group(1)), saved.group(2));
  }
}
