package io.monitor.server.analysis;

import io.monitor.server.entity.AnalysisEntity;

public record AnalysisRequest(
    Long issueId, String question, int hours, String language, String timeZone) {

  static AnalysisRequest from(final AnalysisEntity entity) {
    return new AnalysisRequest(
        entity.getIssueId(),
        entity.getQuestion(),
        entity.getHours(),
        entity.getLanguage(),
        entity.getTimeZone());
  }
}
