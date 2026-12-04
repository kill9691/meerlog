package io.monitor.collector;

import java.nio.charset.Charset;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("collector")
record CollectorProperties(String serverUrl, String host, String logDir, Charset logCharset) {

  Path logDirPath() {
    return Path.of(logDir).toAbsolutePath().normalize();
  }
}
