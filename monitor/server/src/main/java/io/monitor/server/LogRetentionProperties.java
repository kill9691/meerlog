package io.monitor.server;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("monitor.log-retention")
public record LogRetentionProperties(@Min(1) int days) {}
