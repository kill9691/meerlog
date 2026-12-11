package io.monitor.server.controller.issues;

import io.monitor.server.dto.issues.IssuesTrendingDto;
import io.monitor.server.service.issues.IssuesTrendingService;
import io.monitor.server.vo.issues.IssuesTrendingVo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/issues/trending")
public class IssuesTrendingController {

  private static final String DEFAULT_LIMIT = "5";
  private static final int MAX_LIMIT = 20;

  private final IssuesTrendingService issuesTrendingService;

  public IssuesTrendingController(final IssuesTrendingService issuesTrendingService) {
    this.issuesTrendingService = issuesTrendingService;
  }

  @GetMapping
  public List<IssuesTrendingVo.Get.Issue> findTrending(
      @RequestParam(defaultValue = DEFAULT_LIMIT) @Min(1) @Max(MAX_LIMIT) final int limit) {
    return issuesTrendingService.findTrending(new IssuesTrendingDto.Get.Req(limit));
  }
}
