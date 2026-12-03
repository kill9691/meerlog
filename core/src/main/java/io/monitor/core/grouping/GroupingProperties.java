package io.monitor.core.grouping;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * @param appPackages 자사 패키지 prefix (예: com.mycompany). fingerprint는 이 패키지 프레임을 우선 사용.
 *                    비어 있거나 매칭되는 프레임이 없으면 전체 프레임 상위 N개를 사용
 * @param maxFrames   fingerprint에 쓰는 프레임 수
 */
@Validated
@ConfigurationProperties("monitor.grouping")
public record GroupingProperties(
        @DefaultValue List<String> appPackages,
        @DefaultValue("5") @Min(1) int maxFrames) {
}
