package io.monitor.collector;

import java.nio.charset.Charset;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("collector")
record CollectorProperties(
    String serverUrl, String serverToken, String host, String logDir, Charset logCharset) {

  Path logDirPath() {
    return Path.of(logDir).toAbsolutePath().normalize();
  }

  @Override
  public String toString() {
    return "CollectorProperties[serverUrl=%s, host=%s, logDir=%s, logCharset=%s]"
        .formatted(serverUrl, host, logDir, logCharset);
  }
}
