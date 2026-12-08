package io.monitor.server.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "collector_heartbeat")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CollectorHeartbeatEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long collectorId;
  private String host;
  private Instant receivedAt;

  @ElementCollection
  @CollectionTable(
      name = "collector_heartbeat_app",
      joinColumns = @JoinColumn(name = "heartbeat_id"))
  @OrderColumn(name = "sort_order")
  private List<CollectorHeartbeatAppEntity> apps;

  public void update(
      final Instant changedReceivedAt, final List<CollectorHeartbeatAppEntity> changedApps) {
    receivedAt = changedReceivedAt;
    apps.clear();
    apps.addAll(changedApps);
  }
}
