package io.monitor.core.log;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** ClickHouse 원본 에러 로그 조회 (Step 5-1 검증용. 이슈 API는 5-3에서 별도) */
@RestController
@RequestMapping("/api/logs")
public class ErrorLogController {

    private final ErrorLogRepository repository;
    private final Clock clock;

    public ErrorLogController(ErrorLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * 최근 에러 로그.
     *
     * @param minutes 조회 기간 (기본 60분, 최대 7일)
     * @param service 서비스명 필터 (선택)
     * @param limit   최대 건수 (기본 50, 최대 500)
     */
    @GetMapping("/errors")
    public List<ErrorLog> recentErrors(
            @RequestParam(defaultValue = "60") @Min(1) @Max(10_080) int minutes,
            @RequestParam(required = false) String service,
            @RequestParam(defaultValue = "50") @Min(1) @Max(500) int limit) {
        Instant to = clock.instant();
        Instant from = to.minus(Duration.ofMinutes(minutes));
        String serviceFilter = (service == null || service.isBlank()) ? null : service;
        return repository.findErrors(from, to, serviceFilter, limit);
    }
}
