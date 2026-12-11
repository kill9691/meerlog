package io.monitor.server.controller;

import io.monitor.server.dto.IssuesDto;
import io.monitor.server.service.IssuesService;
import io.monitor.server.vo.IssuesVo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/issues")
public class IssuesController {

  private static final String DEFAULT_LIMIT = "50";
  private static final int MAX_LIMIT = 500;

  private final IssuesService issuesService;

  public IssuesController(final IssuesService issuesService) {
    this.issuesService = issuesService;
  }

  @GetMapping
  public List<IssuesVo.Get.Issue> findRecent(
      @RequestParam(required = false) final String app,
      @RequestParam(defaultValue = DEFAULT_LIMIT) @Min(1) @Max(MAX_LIMIT) final int limit,
      @RequestParam(required = false) final Instant createdFrom) {
    return issuesService.findRecent(new IssuesDto.Get.Req(app, limit, createdFrom));
  }

  @GetMapping("/{id}")
  public ResponseEntity<IssuesVo.Get.Issue> findById(@PathVariable final long id) {
    return ResponseEntity.of(issuesService.findById(id));
  }

  @PostMapping("/{id}/hide")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void hide(@PathVariable final long id) {
    issuesService.hide(id);
  }
}
