package io.monitor.core.detect;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/** PostgreSQL에 저장하는 폴링 상태: 커서(poll_cursor)와 처리한 로그 키(processed_event) */
@Component
public class PollStateStore {

    /** 모든 폴러 트랜잭션이 공유하는 advisory lock 키 (Core 여러 대일 때 직렬화) */
    static final long DETECTOR_LOCK_KEY = 0x4D4F4E_4445544543L; // "MONDETEC"

    private final JdbcClient pg;

    public PollStateStore(JdbcClient pg) {
        this.pg = pg;
    }

    public OptionalLong cursor(String name) {
        return pg.sql("SELECT position_nanos FROM poll_cursor WHERE name = :name")
                .param("name", name)
                .query(Long.class)
                .optional()
                .map(OptionalLong::of)
                .orElse(OptionalLong.empty());
    }

    /** 커서는 앞으로만 이동 */
    public void advanceCursor(String name, long positionNanos) {
        pg.sql("""
                INSERT INTO poll_cursor (name, position_nanos, updated_at)
                VALUES (:name, :pos, now())
                ON CONFLICT (name) DO UPDATE
                   SET position_nanos = GREATEST(poll_cursor.position_nanos, EXCLUDED.position_nanos),
                       updated_at = now()
                """)
                .param("name", name)
                .param("pos", positionNanos)
                .update();
    }

    /** 현재 트랜잭션이 끝날 때까지 폴러 락 획득 (트랜잭션 안에서 호출) */
    public void lockForDetection() {
        pg.sql("SELECT pg_advisory_xact_lock(:key)").param("key", DETECTOR_LOCK_KEY).query().singleRow();
    }

    /**
     * 처리 키 기록. 이미 있는 키는 무시하고, 이번에 새로 기록된 키만 반환한다.
     * (트랜잭션 안에서 호출해야 이슈 집계와 원자적으로 묶인다)
     */
    public Set<Long> markProcessed(List<ErrorEvent> events) {
        if (events.isEmpty()) {
            return Set.of();
        }
        long[] keys = events.stream().mapToLong(ErrorEvent::eventKey).toArray();
        long[] times = events.stream().mapToLong(ErrorEvent::timestampNanos).toArray();
        List<Long> inserted = pg.sql("""
                INSERT INTO processed_event (event_key, event_time_nanos)
                SELECT * FROM unnest(CAST(:keys AS bigint[]), CAST(:times AS bigint[]))
                ON CONFLICT (event_key) DO NOTHING
                RETURNING event_key
                """)
                .param("keys", keys)
                .param("times", times)
                .query(Long.class)
                .list();
        return new HashSet<>(inserted);
    }

    /** lookback 밖으로 밀려난 처리 키 정리 */
    public int pruneProcessedBefore(long nanos) {
        return pg.sql("DELETE FROM processed_event WHERE event_time_nanos < :before")
                .param("before", nanos)
                .update();
    }
}
