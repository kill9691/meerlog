package io.monitor.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "issue")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String app;
  private String fingerprint;
  private String title;
  private String location;
  private long eventCount;
  private Instant firstSeen;
  private Instant lastSeen;
  private String[] hosts;
  private boolean hidden;

  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant reopenedAt;

  public void hide() {
    hidden = true;
  }

  public void addEvents(
      final String host,
      final int count,
      final Instant first,
      final Instant last,
      final Instant now) {
    if (hidden) {
      restart(first, last);
      reopenedAt = now;
    }
    eventCount += count;
    if (first.isBefore(firstSeen)) {
      firstSeen = first;
    }
    if (last.isAfter(lastSeen)) {
      lastSeen = last;
    }
    if (!Arrays.asList(hosts).contains(host)) {
      hosts = Stream.concat(Arrays.stream(hosts), Stream.of(host)).toArray(String[]::new);
    }
  }

  private void restart(final Instant first, final Instant last) {
    hidden = false;
    eventCount = 0;
    firstSeen = first;
    lastSeen = last;
    hosts = new String[0];
  }
}
