package io.monitor.server.vo;

import io.monitor.server.entity.AnalysisEntity;
import java.time.Instant;
import java.util.List;

public interface AnalysesVo {

  interface Get {

    record Summary(
        long id,
        Long issueId,
        String question,
        int hours,
        AnalysisEntity.Status status,
        Instant createdAt) {

      public static Summary from(final AnalysisEntity entity) {
        return new Summary(
            entity.getId(),
            entity.getIssueId(),
            entity.getQuestion(),
            entity.getHours(),
            entity.getStatus(),
            entity.getCreatedAt());
      }
    }

    record Analysis(
        long id,
        Long issueId,
        String question,
        int hours,
        AnalysisEntity.Status status,
        Instant createdAt,
        Instant finishedAt,
        String model,
        List<String> steps,
        String result,
        String problem) {

      public static Analysis from(final AnalysisEntity entity) {
        return new Analysis(
            entity.getId(),
            entity.getIssueId(),
            entity.getQuestion(),
            entity.getHours(),
            entity.getStatus(),
            entity.getCreatedAt(),
            entity.getFinishedAt(),
            entity.getModel(),
            List.of(entity.getSteps()),
            entity.getResult(),
            entity.getProblem());
      }
    }
  }
}
