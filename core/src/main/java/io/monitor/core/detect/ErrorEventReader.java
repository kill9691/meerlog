package io.monitor.core.detect;

import io.monitor.core.clickhouse.ClickHouseConfig;
import io.monitor.core.log.ErrorLogRepository;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ClickHouse otel_logs에서 에러를 (Timestamp, event_key) 순 keyset 페이징으로 읽는다.
 * lookback 구간에 이미 처리한 로그가 많아도 페이지가 항상 앞으로 진행한다.
 */
@Component
public class ErrorEventReader {

    /** (Timestamp, event_key) 바로 다음부터 읽기 위한 위치 */
    public record Position(long timestampNanos, long eventKey) {
    }

    private static final String SELECT = """
            SELECT toUnixTimestamp64Nano(Timestamp) AS ts_nanos,
                   reinterpretAsInt64(cityHash64(Timestamp, ServiceName, TraceId, SpanId, Body,
                                                 LogAttributes['exception.stacktrace'])) AS event_key,
                   ServiceName,
                   Body,
                   LogAttributes['exception.type']       AS ex_type,
                   LogAttributes['exception.message']    AS ex_message,
                   LogAttributes['exception.stacktrace'] AS ex_stacktrace,
                   TraceId
            FROM otel_logs
            WHERE Timestamp >= fromUnixTimestamp64Nano(:fromNanos)
              AND Timestamp <  fromUnixTimestamp64Nano(:toNanos)
              AND SeverityNumber >= :minSeverity
            """;

    private static final String AFTER = """
              AND (Timestamp, event_key) > (fromUnixTimestamp64Nano(:afterTs), :afterKey)
            """;

    private static final String ORDER = """
            ORDER BY Timestamp, event_key
            LIMIT :limit
            """;

    private final JdbcClient clickHouse;

    public ErrorEventReader(@Qualifier(ClickHouseConfig.QUALIFIER) JdbcClient clickHouse) {
        this.clickHouse = clickHouse;
    }

    /** [fromNanos, toNanos) 구간에서 after 다음 에러를 최대 limit건 */
    public List<ErrorEvent> readPage(long fromNanos, long toNanos, @Nullable Position after, int limit) {
        var spec = clickHouse.sql(SELECT + (after != null ? AFTER : "") + ORDER)
                .param("fromNanos", fromNanos)
                .param("toNanos", toNanos)
                .param("minSeverity", ErrorLogRepository.ERROR_SEVERITY)
                .param("limit", limit);
        if (after != null) {
            spec = spec.param("afterTs", after.timestampNanos()).param("afterKey", after.eventKey());
        }
        return spec.query((rs, i) -> new ErrorEvent(
                rs.getLong("ts_nanos"),
                rs.getLong("event_key"),
                rs.getString("ServiceName"),
                emptyToNull(rs.getString("Body")),
                emptyToNull(rs.getString("ex_type")),
                emptyToNull(rs.getString("ex_message")),
                emptyToNull(rs.getString("ex_stacktrace")),
                emptyToNull(rs.getString("TraceId"))
        )).list();
    }

    private static @Nullable String emptyToNull(@Nullable String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }
}
