package io.monitor.core.detect;

import org.jspecify.annotations.Nullable;

/**
 * 폴러가 ClickHouse에서 읽은 에러 로그 1건.
 *
 * @param eventKey 로그 식별 키. otel_logs에 고유 ID가 없어 ClickHouse에서
 *                 cityHash64(Timestamp, ServiceName, TraceId, SpanId, Body, stacktrace)로 계산
 */
public record ErrorEvent(
        long timestampNanos,
        long eventKey,
        String serviceName,
        @Nullable String body,
        @Nullable String exceptionType,
        @Nullable String exceptionMessage,
        @Nullable String stacktrace,
        @Nullable String traceId) {
}
