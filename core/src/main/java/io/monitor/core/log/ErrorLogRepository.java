package io.monitor.core.log;

import io.monitor.core.clickhouse.ClickHouseConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * otel.otel_logs 조회. 스키마는 docs/schema-otel_logs.sql 기준.
 *
 * <ul>
 *   <li>에러 판별은 SeverityNumber >= 17 (SeverityText는 로거마다 ERROR/SEVERE 등으로 다름)</li>
 *   <li>정렬키가 Timestamp 기반이라 Timestamp 범위 조건을 항상 건다</li>
 *   <li>Timestamp는 DateTime64(9). 드라이버 타임존 변환을 피하려고 epoch 나노초로 주고받는다</li>
 * </ul>
 */
@Repository
public class ErrorLogRepository {

    static final int ERROR_SEVERITY = 17;

    private static final String SELECT_ERRORS = """
            SELECT toUnixTimestamp64Nano(Timestamp)       AS ts_nanos,
                   ServiceName,
                   SeverityText,
                   SeverityNumber,
                   Body,
                   LogAttributes['exception.type']        AS ex_type,
                   LogAttributes['exception.message']     AS ex_message,
                   TraceId,
                   SpanId
            FROM otel_logs
            WHERE Timestamp >= fromUnixTimestamp64Nano(:fromNanos)
              AND Timestamp <  fromUnixTimestamp64Nano(:toNanos)
              AND SeverityNumber >= :minSeverity
            """;

    private final JdbcClient clickHouse;

    public ErrorLogRepository(@Qualifier(ClickHouseConfig.QUALIFIER) JdbcClient clickHouse) {
        this.clickHouse = clickHouse;
    }

    public List<ErrorLog> findErrors(Instant from, Instant to, @Nullable String serviceName, int limit) {
        String sql = SELECT_ERRORS
                + (serviceName != null ? "  AND ServiceName = :service\n" : "")
                + "ORDER BY Timestamp DESC\nLIMIT :limit";

        var spec = clickHouse.sql(sql)
                .param("fromNanos", toEpochNanos(from))
                .param("toNanos", toEpochNanos(to))
                .param("minSeverity", ERROR_SEVERITY)
                .param("limit", limit);
        if (serviceName != null) {
            spec = spec.param("service", serviceName);
        }

        return spec.query((rs, i) -> new ErrorLog(
                fromEpochNanos(rs.getLong("ts_nanos")),
                rs.getString("ServiceName"),
                rs.getString("SeverityText"),
                rs.getInt("SeverityNumber"),
                rs.getString("Body"),
                emptyToNull(rs.getString("ex_type")),
                emptyToNull(rs.getString("ex_message")),
                emptyToNull(rs.getString("TraceId")),
                emptyToNull(rs.getString("SpanId"))
        )).list();
    }

    static long toEpochNanos(Instant t) {
        return Math.addExact(Math.multiplyExact(t.getEpochSecond(), 1_000_000_000L), t.getNano());
    }

    static Instant fromEpochNanos(long nanos) {
        return Instant.ofEpochSecond(Math.floorDiv(nanos, 1_000_000_000L), Math.floorMod(nanos, 1_000_000_000L));
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }
}
