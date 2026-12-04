package io.monitor.server.vo;

import java.util.List;

public interface McpVo {

  int MAX_MESSAGE_CHARS = 8_000;
  int MAX_TOTAL_MESSAGE_CHARS = 30_000;

  record IssueWithLogs(IssuesVo.Get.Issue issue, List<LogsVo.Get.Log> logs) {}

  static List<LogsVo.Get.Log> shorten(final List<LogsVo.Get.Log> logs) {
    final int maxChars =
        Math.min(MAX_MESSAGE_CHARS, MAX_TOTAL_MESSAGE_CHARS / Math.max(1, logs.size()));
    return logs.stream().map(log -> shorten(log, maxChars)).toList();
  }

  private static LogsVo.Get.Log shorten(final LogsVo.Get.Log log, final int maxChars) {
    return new LogsVo.Get.Log(
        log.id(),
        log.loggedAt(),
        log.host(),
        log.app(),
        log.level(),
        log.logger(),
        withoutMiddle(log.message(), maxChars),
        log.issueId());
  }

  private static String withoutMiddle(final String message, final int maxChars) {
    final int omitted = message.length() - maxChars;
    if (omitted <= 0) {
      return message;
    }
    final int headChars = maxChars / 2;
    return message.substring(0, headChars)
        + "\n... ("
        + omitted
        + "자 생략) ...\n"
        + message.substring(headChars + omitted);
  }
}
