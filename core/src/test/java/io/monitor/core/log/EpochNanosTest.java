package io.monitor.core.log;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EpochNanosTest {

    @Test
    void 나노초_왕복_변환() {
        Instant t = Instant.parse("2026-12-02T09:00:38.787263200Z");
        long nanos = ErrorLogRepository.toEpochNanos(t);

        assertThat(nanos).isEqualTo(1_796_202_038_787_263_200L);
        assertThat(ErrorLogRepository.fromEpochNanos(nanos)).isEqualTo(t);
    }
}
