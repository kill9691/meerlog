package io.monitor.server.service.collectors;

import io.monitor.server.dto.collectors.CollectorsHeartbeatDto;
import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.entity.CollectorHeartbeatAppEntity;
import io.monitor.server.entity.CollectorHeartbeatEntity;
import io.monitor.server.repository.CollectorHeartbeatQueryRepository;
import io.monitor.server.repository.CollectorHeartbeatRepository;
import io.monitor.server.repository.CollectorQueryRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CollectorsHeartbeatService {

  private static final Duration HOST_RETENTION = Duration.ofDays(7);

  private final CollectorQueryRepository collectorQueryRepository;
  private final CollectorHeartbeatRepository collectorHeartbeatRepository;
  private final CollectorHeartbeatQueryRepository collectorHeartbeatQueryRepository;
  private final Clock clock;

  public CollectorsHeartbeatService(
      final CollectorQueryRepository collectorQueryRepository,
      final CollectorHeartbeatRepository collectorHeartbeatRepository,
      final CollectorHeartbeatQueryRepository collectorHeartbeatQueryRepository,
      final Clock clock) {
    this.collectorQueryRepository = collectorQueryRepository;
    this.collectorHeartbeatRepository = collectorHeartbeatRepository;
    this.collectorHeartbeatQueryRepository = collectorHeartbeatQueryRepository;
    this.clock = clock;
  }

  @Transactional
  public CollectorsHeartbeatDto.Post.Res save(
      final long collectorId, final CollectorsHeartbeatDto.Post.Req req) {
    final CollectorEntity collector =
        collectorQueryRepository
            .findForUpdate(collectorId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    final Instant receivedAt = clock.instant();
    collectorHeartbeatRepository.deleteAll(
        collectorHeartbeatQueryRepository.findReceivedBefore(
            collectorId, receivedAt.minus(HOST_RETENTION)));
    final List<CollectorHeartbeatAppEntity> apps =
        req.apps().stream().map(CollectorsHeartbeatService::toEntity).toList();
    final Optional<CollectorHeartbeatEntity> saved =
        collectorHeartbeatQueryRepository.find(collectorId, req.host());
    if (saved.isPresent()) {
      saved.get().update(receivedAt, apps);
    } else {
      collectorHeartbeatRepository.save(
          CollectorHeartbeatEntity.builder()
              .collectorId(collectorId)
              .host(req.host())
              .receivedAt(receivedAt)
              .apps(new ArrayList<>(apps))
              .build());
    }
    return toRes(collector);
  }

  private static CollectorsHeartbeatDto.Post.Res toRes(final CollectorEntity collector) {
    return new CollectorsHeartbeatDto.Post.Res(
        collector.getApps().stream()
            .filter(app -> app.getLogFormat() != null)
            .map(CollectorsHeartbeatService::toResApp)
            .toList());
  }

  private static CollectorsHeartbeatDto.Post.Res.App toResApp(final CollectorAppEntity app) {
    return new CollectorsHeartbeatDto.Post.Res.App(app.getName(), app.getLogFormat());
  }

  private static CollectorHeartbeatAppEntity toEntity(
      final CollectorsHeartbeatDto.Post.App app) {
    return CollectorHeartbeatAppEntity.builder()
        .name(app.name())
        .logStatus(app.logStatus())
        .lastLogAt(app.lastLogAt())
        .health(app.health())
        .logFormatStatus(app.logFormatStatus())
        .formats(distinctFormats(app.formats()))
        .build();
  }

  private static List<String> distinctFormats(final List<String> formats) {
    if (formats == null) {
      return List.of();
    }
    return formats.stream().filter(Objects::nonNull).distinct().toList();
  }
}
