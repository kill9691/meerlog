package io.monitor.server.service.collectors;

import io.monitor.server.entity.CollectorHeartbeatEntity;
import io.monitor.server.repository.CollectorHeartbeatQueryRepository;
import io.monitor.server.repository.CollectorQueryRepository;
import io.monitor.server.vo.collectors.CollectorsStatusVo;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class CollectorsStatusService {

  private final CollectorQueryRepository collectorQueryRepository;
  private final CollectorHeartbeatQueryRepository collectorHeartbeatQueryRepository;
  private final Clock clock;

  public CollectorsStatusService(
      final CollectorQueryRepository collectorQueryRepository,
      final CollectorHeartbeatQueryRepository collectorHeartbeatQueryRepository,
      final Clock clock) {
    this.collectorQueryRepository = collectorQueryRepository;
    this.collectorHeartbeatQueryRepository = collectorHeartbeatQueryRepository;
    this.clock = clock;
  }

  public List<CollectorsStatusVo.Get.Collector> findAll() {
    final Map<Long, List<CollectorHeartbeatEntity>> heartbeats =
        collectorHeartbeatQueryRepository.findAllWithApps().stream()
            .collect(
                Collectors.groupingBy(
                    CollectorHeartbeatEntity::getCollectorId,
                    Collectors.collectingAndThen(
                        Collectors.toMap(
                            CollectorHeartbeatEntity::getId,
                            Function.identity(),
                            (first, second) -> first),
                        byId -> List.copyOf(byId.values()))));
    final Instant now = clock.instant();
    return collectorQueryRepository.findAllWithApps().stream()
        .map(
            collector ->
                CollectorsStatusVo.Get.Collector.from(
                    collector, heartbeats.getOrDefault(collector.getId(), List.of()), now))
        .toList();
  }
}
