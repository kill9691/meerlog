package io.monitor.server.controller.collectors.logformat;

import io.monitor.server.dto.collectors.logformat.CollectorsLogFormatTestDto;
import io.monitor.server.service.collectors.logformat.CollectorsLogFormatTestService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/collectors/log-format/test")
public class CollectorsLogFormatTestController {

  private final CollectorsLogFormatTestService collectorsLogFormatTestService;

  public CollectorsLogFormatTestController(
      final CollectorsLogFormatTestService collectorsLogFormatTestService) {
    this.collectorsLogFormatTestService = collectorsLogFormatTestService;
  }

  @PostMapping
  public CollectorsLogFormatTestDto.Post.Res test(
      @RequestBody @Valid final CollectorsLogFormatTestDto.Post.Req req) {
    return collectorsLogFormatTestService.test(req);
  }
}
