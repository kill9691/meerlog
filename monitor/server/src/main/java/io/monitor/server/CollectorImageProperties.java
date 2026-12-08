package io.monitor.server;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("monitor")
public record CollectorImageProperties(@NotBlank String collectorImage) {}
