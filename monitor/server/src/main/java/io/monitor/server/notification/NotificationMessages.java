package io.monitor.server.notification;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class NotificationMessages {

  public static final int MAX_LENGTH = 1500;

  private static final String KOREAN = "ko";
  private static final String PREFIX = "[Meerlog] ";
  private static final String SEPARATOR = " · ";
  private static final String NEW_LINE = "\n";
  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

  private NotificationMessages() {}

  public static String text(
      final NotificationEvent event, final String language, final String publicUrl) {
    final boolean korean = KOREAN.equals(language);
    final List<String> lines =
        switch (event) {
          case NotificationEvent.Issue issue -> issueLines(issue, korean, publicUrl);
          case NotificationEvent.Collector collector ->
              collectorLines(collector, korean, publicUrl);
          case NotificationEvent.App app -> appLines(app, korean, publicUrl);
        };
    return String.join(NEW_LINE, lines);
  }

  public static String test(final String language) {
    return PREFIX + pick(KOREAN.equals(language), "테스트 알림입니다", "Test notification");
  }

  public static String withSkipped(final String text, final long skipped, final String language) {
    if (skipped <= 0) {
      return truncate(text, MAX_LENGTH);
    }
    final String note =
        NEW_LINE
            + pick(
                KOREAN.equals(language),
                "(+" + skipped + "건 생략)",
                "(+" + skipped + " more skipped)");
    return truncate(text, MAX_LENGTH - note.length()) + note;
  }

  private static List<String> issueLines(
      final NotificationEvent.Issue issue, final boolean korean, final String publicUrl) {
    final List<String> lines = new ArrayList<>();
    lines.add(PREFIX + issueKind(issue, korean) + SEPARATOR + issue.app());
    lines.add(issue.title());
    if (issue.location() != null && !issue.location().isBlank()) {
      lines.add(pick(korean, "위치: ", "Location: ") + issue.location());
    }
    lines.add(pick(korean, "호스트: ", "Hosts: ") + issue.host());
    addLink(lines, publicUrl, "/issues/" + issue.issueId());
    return lines;
  }

  private static List<String> collectorLines(
      final NotificationEvent.Collector collector,
      final boolean korean,
      final String publicUrl) {
    final List<String> lines = new ArrayList<>();
    if (collector.online()) {
      lines.add(
          PREFIX
              + pick(korean, "수집기 복구", "Collector back online")
              + SEPARATOR
              + collector.collectorName());
    } else {
      lines.add(
          PREFIX
              + pick(korean, "수집기 끊김", "Collector disconnected")
              + SEPARATOR
              + collector.collectorName()
              + lastHeartbeat(collector.lastHeartbeatAt(), korean));
    }
    addLink(lines, publicUrl, "/collectors/" + collector.collectorId());
    return lines;
  }

  private static List<String> appLines(
      final NotificationEvent.App app, final boolean korean, final String publicUrl) {
    final List<String> lines = new ArrayList<>();
    final String target = app.collectorName() + " / " + app.app();
    if (app.ok()) {
      lines.add(PREFIX + pick(korean, "앱 복구", "App recovered") + SEPARATOR + target);
    } else {
      lines.add(
          PREFIX
              + pick(korean, "앱 이상", "App down")
              + SEPARATOR
              + target
              + " ("
              + reason(app.reason(), korean)
              + ")");
    }
    addLink(lines, publicUrl, "/collectors/" + app.collectorId());
    return lines;
  }

  private static String issueKind(final NotificationEvent.Issue issue, final boolean korean) {
    if (issue.reopened()) {
      return pick(korean, "이슈 재발", "Issue reopened");
    }
    return pick(korean, "새 이슈", "New issue");
  }

  private static String lastHeartbeat(final Instant lastHeartbeatAt, final boolean korean) {
    if (lastHeartbeatAt == null) {
      return "";
    }
    return " ("
        + pick(korean, "마지막 신호 ", "last heartbeat ")
        + TIME.format(lastHeartbeatAt)
        + ")";
  }

  private static String reason(final NotificationEvent.DownReason reason, final boolean korean) {
    return switch (reason) {
      case HEALTH_CHECK_FAILED -> pick(korean, "헬스 체크 실패", "health check failed");
      case LOG_FOLDER_MISSING -> pick(korean, "로그 폴더 없음", "log folder missing");
      case NO_LOG_FILE -> pick(korean, "로그 파일 없음", "no log file");
      case READ_ERROR -> pick(korean, "읽기 오류", "read error");
    };
  }

  private static void addLink(final List<String> lines, final String publicUrl, final String path) {
    if (publicUrl != null) {
      lines.add(publicUrl + path);
    }
  }

  private static String pick(final boolean korean, final String ko, final String en) {
    if (korean) {
      return ko;
    }
    return en;
  }

  private static String truncate(final String text, final int maxLength) {
    if (text.length() <= maxLength) {
      return text;
    }
    int end = maxLength;
    if (Character.isHighSurrogate(text.charAt(end - 1))) {
      end--;
    }
    return text.substring(0, end);
  }
}
