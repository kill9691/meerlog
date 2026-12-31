package io.monitor.collector;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("collector")
record CollectorProperties(
    String serverUrl,
    String serverToken,
    String host,
    String logDir,
    Charset logCharset,
    String healthUrls,
    String stateDir) {

  private static final Logger log = LoggerFactory.getLogger(CollectorProperties.class);
  private static final String ENTRY_SEPARATOR = ",";
  private static final char NAME_SEPARATOR = '=';

  Path logDirPath() {
    return Path.of(logDir).toAbsolutePath().normalize();
  }

  Optional<Path> stateDirPath() {
    if (stateDir == null || stateDir.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(Path.of(stateDir).toAbsolutePath().normalize());
  }

  Map<String, String> healthUrlsByApp() {
    final Map<String, String> urls = new LinkedHashMap<>();
    if (healthUrls == null) {
      return urls;
    }
    for (final String entry : healthUrls.split(ENTRY_SEPARATOR)) {
      addHealthUrl(entry.strip(), urls);
    }
    return urls;
  }

  private static void addHealthUrl(final String entry, final Map<String, String> urls) {
    if (entry.isEmpty()) {
      return;
    }
    final int separator = entry.indexOf(NAME_SEPARATOR);
    if (separator < 0) {
      log.warn("HEALTH_URLS 항목은 앱이름=주소 형식이어야 합니다: {}", entry);
      return;
    }
    final String app = entry.substring(0, separator).strip();
    final String url = entry.substring(separator + 1).strip();
    if (app.isEmpty() || url.isEmpty()) {
      log.warn("HEALTH_URLS 항목에 앱 이름이나 주소가 없습니다: {}", entry);
      return;
    }
    urls.put(app, url);
  }

  @Override
  public String toString() {
    return "CollectorProperties[serverUrl=%s, host=%s, logDir=%s, logCharset=%s]"
        .formatted(serverUrl, host, logDir, logCharset);
  }
}
