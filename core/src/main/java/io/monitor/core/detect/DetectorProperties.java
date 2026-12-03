package io.monitor.core.detect;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param enabled         폴러 on/off
 * @param interval        폴링 주기 (이전 실행 종료 후 대기)
 * @param lookback        매번 커서보다 이만큼 앞부터 다시 읽는다. 늦게 도착한 로그(재전송 등) 누락 방지.
 *                        이보다 더 늦게 도착한 로그는 놓친다 → 근본 해결은 수신 시각 컬럼(존 분리 단계)
 * @param batchSize       ClickHouse 1회 조회 건수 (= PG 트랜잭션 1개 단위)
 * @param initialBackfill 커서가 없을 때(최초 기동) 현재 시각보다 얼마나 이전부터 읽을지
 */
@Validated
@ConfigurationProperties("monitor.detector")
public record DetectorProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10s") Duration interval,
        @DefaultValue("5m") Duration lookback,
        @DefaultValue("1000") @Min(1) @Max(10_000) int batchSize,
        @DefaultValue("1h") Duration initialBackfill) {
}
