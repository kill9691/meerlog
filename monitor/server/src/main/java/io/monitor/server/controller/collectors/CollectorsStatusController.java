package io.monitor.server.controller.collectors;

import io.monitor.server.service.collectors.CollectorsStatusService;
import io.monitor.server.vo.collectors.CollectorsStatusVo;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/collectors/status")
public class CollectorsStatusController {

  private final CollectorsStatusService collectorsStatusService;

  public CollectorsStatusController(final CollectorsStatusService collectorsStatusService) {
    this.collectorsStatusService = collectorsStatusService;
  }

  @GetMapping
  public List<CollectorsStatusVo.Get.Collector> findAll() {
    return collectorsStatusService.findAll();
  }
}
