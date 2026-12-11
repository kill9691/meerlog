package io.monitor.server.controller.dashboard;

import io.monitor.server.dto.dashboard.DashboardSummaryDto;
import io.monitor.server.service.dashboard.DashboardSummaryService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard/summary")
public class DashboardSummaryController {

  private final DashboardSummaryService dashboardSummaryService;

  public DashboardSummaryController(final DashboardSummaryService dashboardSummaryService) {
    this.dashboardSummaryService = dashboardSummaryService;
  }

  @GetMapping
  public DashboardSummaryDto.Get.Res find(@RequestParam final Instant since) {
    return dashboardSummaryService.find(new DashboardSummaryDto.Get.Req(since));
  }
}
