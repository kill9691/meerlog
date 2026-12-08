package io.monitor.collector;

import io.monitor.collector.Heartbeat.Health;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class HealthChecker {

  private static final Logger log = LoggerFactory.getLogger(HealthChecker.class);
  private static final Duration TIMEOUT = Duration.ofSeconds(3);
  private static final int FIRST_UP_STATUS = 200;
  private static final int FIRST_DOWN_STATUS = 500;

  private final HttpClient httpClient =
      HttpClient.newBuilder()
          .version(HttpClient.Version.HTTP_1_1)
          .followRedirects(HttpClient.Redirect.NEVER)
          .connectTimeout(TIMEOUT)
          .build();

  Map<String, Health> checkAll(final Map<String, String> urlsByApp) {
    final Map<String, CompletableFuture<Health>> checking = new LinkedHashMap<>();
    urlsByApp.forEach((app, url) -> checking.put(app, check(url)));
    final Map<String, Health> healthByApp = new LinkedHashMap<>();
    checking.forEach((app, health) -> healthByApp.put(app, health.join()));
    return healthByApp;
  }

  private CompletableFuture<Health> check(final String url) {
    try {
      final HttpRequest request =
          HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).GET().build();
      return httpClient
          .sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
          .thenApply(HealthChecker::healthOf)
          .exceptionally(e -> down(url, e))
          .completeOnTimeout(Health.DOWN, TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
    } catch (final IllegalArgumentException e) {
      return CompletableFuture.completedFuture(down(url, e));
    }
  }

  private static Health healthOf(final HttpResponse<InputStream> response) {
    closeQuietly(response.body());
    final int status = response.statusCode();
    if (status >= FIRST_UP_STATUS && status < FIRST_DOWN_STATUS) {
      return Health.UP;
    }
    return Health.DOWN;
  }

  private static Health down(final String url, final Throwable e) {
    log.debug("헬스 체크 실패: {} {}", url, e.toString());
    return Health.DOWN;
  }

  private static void closeQuietly(final InputStream body) {
    try {
      body.close();
    } catch (final IOException e) {
      log.debug("헬스 체크 응답을 닫지 못했습니다: {}", e.toString());
    }
  }
}
