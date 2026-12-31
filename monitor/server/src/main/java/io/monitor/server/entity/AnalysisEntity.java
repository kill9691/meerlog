package io.monitor.server.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "analysis")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AnalysisEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long issueId;
  private String question;
  private int hours;
  private String language;
  private String timeZone;

  @Enumerated(EnumType.STRING)
  private Status status;

  private String model;
  @Builder.Default private String[] steps = new String[0];
  private String result;
  private String problem;
  private Instant createdAt;
  private Instant finishedAt;

  public void start(final String model) {
    status = Status.RUNNING;
    this.model = model;
  }

  public void addStep(final String step) {
    steps = Stream.concat(Arrays.stream(steps), Stream.of(step)).toArray(String[]::new);
  }

  public void finish(final String result, final Instant now) {
    status = Status.DONE;
    this.result = result;
    finishedAt = now;
  }

  public void fail(final String problem, final Instant now) {
    status = Status.FAILED;
    this.problem = problem;
    finishedAt = now;
  }

  public enum Status {
    QUEUED,
    RUNNING,
    DONE,
    FAILED
  }
}
