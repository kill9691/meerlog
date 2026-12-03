package io.monitor.core.log;

import java.time.Instant;

/** otel_logs의 에러 로그 1건 (목록용 요약. 스택트레이스는 상세 조회에서) */
public record ErrorLog(
        Instant timestamp,
        String serviceName,
        String severityText,
        int severityNumber,
        String body,
        String exceptionType,
        String exceptionMessage,
        String traceId,
        String spanId) {
}
