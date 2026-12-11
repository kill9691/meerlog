package io.monitor.server.controller;

import io.monitor.server.dto.LogsDto;
import io.monitor.server.service.LogsService;
import io.monitor.server.vo.LogsVo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/logs")
public class LogsController {

  private static final String DEFAULT_HOURS = "24";
  private static final String DEFAULT_LIMIT = "50";
  private static final int MAX_LIMIT = 500;
  private static final String DEFAULT_COUNT_SECONDS = "3600";
  private static final int MIN_COUNT_SECONDS = 60;
  private static final int MAX_COUNT_SECONDS = 604800;

  private final LogsService logsService;

  public LogsController(final LogsService logsService) {
    this.logsService = logsService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void save(@RequestBody @Valid final LogsDto.Post.Req req) {
    logsService.save(req);
  }

  @GetMapping
  public List<LogsVo.Get.Log> findRecent(
      @RequestParam(required = false) final String app,
      @RequestParam(required = false) final String host,
      @RequestParam(required = false) final String level,
      @RequestParam(required = false) final String keyword,
      @RequestParam(required = false) final Long issueId,
      @RequestParam(defaultValue = DEFAULT_HOURS) @Min(1) final int hours,
      @RequestParam(required = false) final Instant from,
      @RequestParam(required = false) final Instant to,
      @RequestParam(required = false) final Instant before,
      @RequestParam(required = false) final Long beforeId,
      @RequestParam(defaultValue = DEFAULT_LIMIT) @Min(1) @Max(MAX_LIMIT) final int limit) {
    return logsService.findRecent(
        new LogsDto.Get.Req(
            app, host, level, keyword, issueId, hours, from, to, before, beforeId, limit));
  }

  @GetMapping("/counts")
  public LogsDto.Get.Counts.Res count(
      @RequestParam(defaultValue = DEFAULT_COUNT_SECONDS)
          @Min(MIN_COUNT_SECONDS)
          @Max(MAX_COUNT_SECONDS)
          final int seconds,
      @RequestParam(required = false) final Instant to) {
    return logsService.count(new LogsDto.Get.Counts.Req(seconds, to));
  }

  @GetMapping("/apps")
  public List<String> findRecentApps() {
    return logsService.findRecentApps();
  }
}
