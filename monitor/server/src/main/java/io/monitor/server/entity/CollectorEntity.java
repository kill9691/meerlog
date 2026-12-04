package io.monitor.server.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "collector")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CollectorEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String serverUrl;
  private String logCharset;
  private String timeZone;

  @Column(updatable = false)
  private String token;

  @ElementCollection
  @CollectionTable(name = "collector_app", joinColumns = @JoinColumn(name = "collector_id"))
  @OrderColumn(name = "sort_order")
  private List<CollectorAppEntity> apps;

  public void update(final CollectorEntity changed) {
    name = changed.name;
    serverUrl = changed.serverUrl;
    logCharset = changed.logCharset;
    timeZone = changed.timeZone;
    apps.clear();
    apps.addAll(changed.apps);
  }
}
