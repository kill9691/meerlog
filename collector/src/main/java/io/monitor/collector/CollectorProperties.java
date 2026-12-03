package io.monitor.collector;

import java.nio.charset.Charset;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("collector")
record CollectorProperties(
    String serverUrl, String host, String app, String logFile, Charset logCharset) {}
