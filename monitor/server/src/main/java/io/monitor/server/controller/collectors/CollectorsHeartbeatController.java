package io.monitor.server.controller.collectors;

import io.monitor.server.dto.collectors.CollectorsHeartbeatDto;
import io.monitor.server.security.CollectorPrincipal;
import io.monitor.server.service.collectors.CollectorsHeartbeatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/collectors/heartbeat")
public class CollectorsHeartbeatController {

  private final CollectorsHeartbeatService collectorsHeartbeatService;

  public CollectorsHeartbeatController(
      final CollectorsHeartbeatService collectorsHeartbeatService) {
    this.collectorsHeartbeatService = collectorsHeartbeatService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void save(
      @AuthenticationPrincipal final CollectorPrincipal collector,
      @RequestBody @Valid final CollectorsHeartbeatDto.Post.Req req) {
    collectorsHeartbeatService.save(collector.collectorId(), req);
  }
}
