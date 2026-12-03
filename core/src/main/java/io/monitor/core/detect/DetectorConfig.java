package io.monitor.core.detect;

import io.monitor.core.grouping.GroupingProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({DetectorProperties.class, GroupingProperties.class})
public class DetectorConfig {

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnBooleanProperty(name = "monitor.detector.enabled", matchIfMissing = true)
    static class Scheduling {
    }
}
