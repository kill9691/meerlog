package io.monitor.server.controller;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.dto.LogsDto;
import io.monitor.server.dto.SettingsDto;
import io.monitor.server.service.IssuesService;
import io.monitor.server.service.LogsService;
import io.monitor.server.vo.IssuesVo;
import io.monitor.server.vo.LogsVo;
import io.monitor.server.vo.McpVo;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class McpTools {

  private static final int DEFAULT_ISSUES = 20;
  private static final int MAX_ISSUES = 100;
  private static final int DEFAULT_LOGS = 50;
  private static final int MAX_LOGS = 200;
  private static final int DEFAULT_HOURS = 24;
  private static final int MAX_HOURS = SettingsDto.MAX_RETENTION_DAYS * 24;
  private static final int MAX_MINUTES = 60;
  private static final int SECONDS_PER_MINUTE = 60;
  private static final int SECONDS_PER_HOUR = 3600;
  private static final int MAX_TREND_HOURS = 168;
  private static final int ISSUE_LOGS = 3;
  private static final Duration ISSUE_LOG_PERIOD = Duration.ofDays(7);

  private final IssuesService issuesService;
  private final LogsService logsService;

  public McpTools(final IssuesService issuesService, final LogsService logsService) {
    this.issuesService = issuesService;
    this.logsService = logsService;
  }

  @McpTool(
      name = "list_issues",
      description = "같은 에러끼리 묶은 이슈 목록을 최근에 발생한 순서로 조회한다. 어떤 에러가 났는지 볼 때 먼저 쓴다. 숨긴 이슈는 나오지 않는다.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
  public List<IssuesVo.Get.Issue> listIssues(
      @McpToolParam(required = false, description = "앱 이름. 정확히 일치해야 한다. 생략하면 모든 앱")
          final String app,
      @McpToolParam(required = false, description = "최대 개수. 1~100, 기본 20") final Integer limit) {
    return issuesService.findRecent(
        new IssuesDto.Get.Req(
            textOrNull(app), inRange("limit", limit, DEFAULT_ISSUES, MAX_ISSUES), null));
  }

  @McpTool(
      name = "get_issue",
      description = "이슈 하나의 정보와 최근에 발생한 로그를 스택트레이스와 함께 조회한다. 에러의 원인을 찾을 때 쓴다.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
  public McpVo.IssueWithLogs getIssue(
      @McpToolParam(description = "이슈 id. list_issues의 id 또는 search_logs의 issueId") final long id) {
    final IssuesVo.Get.Issue issue =
        issuesService
            .findById(id)
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "id가 " + id + "인 이슈가 없습니다. list_issues로 id를 확인하세요."));
    final Instant from =
        Collections.max(List.of(issue.firstSeen(), issue.lastSeen().minus(ISSUE_LOG_PERIOD)));
    final Instant afterLastSeen = issue.lastSeen().plusSeconds(1);
    return new McpVo.IssueWithLogs(
        issue,
        McpVo.shorten(
            logsService.findRecent(
                new LogsDto.Get.Req(
                    null,
                    null,
                    null,
                    null,
                    id,
                    DEFAULT_HOURS,
                    from,
                    afterLastSeen,
                    null,
                    null,
                    ISSUE_LOGS))));
  }

  @McpTool(
      name = "search_logs",
      description =
          "조건에 맞는 로그를 최신순으로 조회한다. 긴 메시지는 가운데를 생략한다. 결과가 적을수록 메시지를 길게 보여주므로 자세히 보려면 조건을 좁힌다.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
  public List<LogsVo.Get.Log> searchLogs(
      @McpToolParam(required = false, description = "앱 이름. 정확히 일치해야 한다") final String app,
      @McpToolParam(required = false, description = "PC 이름. 정확히 일치해야 한다") final String host,
      @McpToolParam(required = false, description = "로그 레벨. ERROR, WARN, INFO, DEBUG, TRACE 중 하나")
          final String level,
      @McpToolParam(required = false, description = "메시지와 스택트레이스에 들어 있는 문자열. 대소문자를 구분하지 않는다")
          final String keyword,
      @McpToolParam(required = false, description = "to부터 거슬러 올라갈 시간. 기본 24. from이 있으면 무시한다")
          final Integer hours,
      @McpToolParam(required = false, description = "시작 시각. 예: 2026-12-04T09:00:00+09:00")
          final String from,
      @McpToolParam(required = false, description = "끝 시각(포함하지 않음). 형식은 from과 같다. 생략하면 현재")
          final String to,
      @McpToolParam(required = false, description = "최대 개수. 1~200, 기본 50") final Integer limit) {
    final Instant start = timeOrNull("from", from);
    final Instant end = timeOrNull("to", to);
    if (start != null && end != null && !start.isBefore(end)) {
      throw new IllegalArgumentException("from은 to보다 앞선 시각이어야 합니다.");
    }
    return McpVo.shorten(
        logsService.findRecent(
            new LogsDto.Get.Req(
                textOrNull(app),
                textOrNull(host),
                upperCaseOrNull(level),
                textOrNull(keyword),
                null,
                inRange("hours", hours, DEFAULT_HOURS, MAX_HOURS),
                start,
                end,
                null,
                null,
                inRange("limit", limit, DEFAULT_LOGS, MAX_LOGS))));
  }

  @McpTool(
      name = "count_logs",
      description = "최근 로그 건수를 앱별, 레벨별로 합산한다. 어느 앱에 에러가 많은지 빠르게 볼 때 쓴다.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
  public Map<String, Map<String, Long>> countLogs(
      @McpToolParam(required = false, description = "최근 몇 분. 1~60, 기본 60") final Integer minutes) {
    final int seconds = inRange("minutes", minutes, MAX_MINUTES, MAX_MINUTES) * SECONDS_PER_MINUTE;
    final Map<String, Map<String, Long>> totals = new TreeMap<>();
    logsService
        .count(new LogsDto.Get.Counts.Req(seconds, null))
        .countsByAppAndLevel()
        .forEach((app, countsByLevel) -> totals.put(app, sumByLevel(countsByLevel)));
    return totals;
  }

  @McpTool(
      name = "count_logs_by_time",
      description =
          "로그 건수의 시간별 추이를 앱별, 레벨별로 조회한다. 언제부터 에러가 늘었는지 볼 때 쓴다. 키는 구간의 시작 시각이고 0건인 구간은 나오지 않는다. 방금 들어온 로그는 빠질 수 있다.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
  public Map<String, Map<String, Map<String, Long>>> countLogsByTime(
      @McpToolParam(required = false, description = "앱 이름. 정확히 일치해야 한다. 생략하면 모든 앱")
          final String app,
      @McpToolParam(
              required = false,
              description = "최근 몇 시간. 1~168, 기본 24. 24 이하면 1시간 단위, 더 길면 24구간 안팎으로 묶는다")
          final Integer hours) {
    final int period = inRange("hours", hours, DEFAULT_HOURS, MAX_TREND_HOURS);
    final long bucketSeconds = Math.ceilDiv(period, DEFAULT_HOURS) * (long) SECONDS_PER_HOUR;
    final String onlyApp = textOrNull(app);
    final LogsDto.Get.Counts.Res counts =
        logsService.count(new LogsDto.Get.Counts.Req(period * SECONDS_PER_HOUR, null));
    final Map<String, Map<String, Map<String, Long>>> trends = new TreeMap<>();
    counts
        .countsByAppAndLevel()
        .forEach(
            (name, countsByLevel) -> {
              if (onlyApp == null || onlyApp.equals(name)) {
                final Map<String, Map<String, Long>> trend = new TreeMap<>();
                countsByLevel.forEach(
                    (level, slots) ->
                        trend.put(level, sumByBucket(counts, slots, bucketSeconds)));
                trends.put(name, trend);
              }
            });
    return trends;
  }

  private static Map<String, Long> sumByBucket(
      final LogsDto.Get.Counts.Res counts, final long[] slots, final long bucketSeconds) {
    final Map<String, Long> totals = new TreeMap<>();
    for (int slot = 0; slot < slots.length; slot++) {
      if (slots[slot] > 0) {
        final long seconds = (counts.firstSlot() + slot) * counts.slotSeconds();
        final Instant bucketAt =
            Instant.ofEpochSecond(Math.floorDiv(seconds, bucketSeconds) * bucketSeconds);
        totals.merge(bucketAt.toString(), slots[slot], Long::sum);
      }
    }
    return totals;
  }

  private static Map<String, Long> sumByLevel(final Map<String, long[]> countsByLevel) {
    final Map<String, Long> totals = new TreeMap<>();
    countsByLevel.forEach((level, counts) -> totals.put(level, Arrays.stream(counts).sum()));
    return totals;
  }

  private static int inRange(
      final String name, final Integer value, final int defaultValue, final int max) {
    final int number = Optional.ofNullable(value).orElse(defaultValue);
    if (number < 1 || number > max) {
      throw new IllegalArgumentException(name + "은(는) 1~" + max + " 사이여야 합니다.");
    }
    return number;
  }

  private static String textOrNull(final String text) {
    return Optional.ofNullable(text)
        .map(value -> value.replace("\0", ""))
        .filter(value -> !value.isBlank())
        .orElse(null);
  }

  private static String upperCaseOrNull(final String text) {
    return Optional.ofNullable(textOrNull(text))
        .map(value -> value.toUpperCase(Locale.ROOT))
        .orElse(null);
  }

  private static Instant timeOrNull(final String name, final String text) {
    return Optional.ofNullable(textOrNull(text)).map(value -> parseTime(name, value)).orElse(null);
  }

  private static Instant parseTime(final String name, final String text) {
    final Instant time;
    try {
      time = OffsetDateTime.parse(text).toInstant();
    } catch (final DateTimeParseException e) {
      throw new IllegalArgumentException(
          name + "은(는) 2026-12-04T09:00:00+09:00처럼 시간대를 포함한 형식이어야 합니다.");
    }
    final Duration distance = Duration.between(time, Instant.now()).abs();
    if (distance.toHours() > MAX_HOURS) {
      throw new IllegalArgumentException(name + "이(가) 조회할 수 있는 기간을 벗어났습니다.");
    }
    return time;
  }
}
