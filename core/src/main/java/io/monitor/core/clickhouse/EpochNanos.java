package io.monitor.core.clickhouse;

import java.time.Duration;
import java.time.Instant;

/**
 * ClickHouse DateTime64(9) ↔ Java 변환용 epoch 나노초.
 * 쿼리에서는 toUnixTimestamp64Nano / fromUnixTimestamp64Nano로 주고받는다 (드라이버 타임존 변환 회피).
 */
public final class EpochNanos {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private EpochNanos() {
    }

    public static long of(Instant t) {
        return Math.addExact(Math.multiplyExact(t.getEpochSecond(), NANOS_PER_SECOND), t.getNano());
    }

    public static long of(Duration d) {
        return d.toNanos();
    }

    public static Instant toInstant(long nanos) {
        return Instant.ofEpochSecond(Math.floorDiv(nanos, NANOS_PER_SECOND), Math.floorMod(nanos, NANOS_PER_SECOND));
    }
}
