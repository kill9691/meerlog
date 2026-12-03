package io.monitor.core.clickhouse;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("monitor.clickhouse")
public record ClickHouseProperties(
        @NotBlank String url,
        @NotBlank String username,
        String password) {
}
