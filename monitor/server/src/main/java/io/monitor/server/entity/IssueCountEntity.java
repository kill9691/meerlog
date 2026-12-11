package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "issue_count")
@IdClass(IssueCountId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueCountEntity {

  @Id private Long issueId;
  @Id private Instant bucketAt;
  private long count;
}
