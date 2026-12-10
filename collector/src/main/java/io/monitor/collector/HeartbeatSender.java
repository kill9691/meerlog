package io.monitor.collector;

import io.monitor.collector.Heartbeat.Health;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class HeartbeatSender implements ApplicationRunner, DisposableBean {

  private static final Logger log = LoggerFactory.getLogger(HeartbeatSender.class);
  private static final String HEARTBEAT_PATH = "/api/collectors/heartbeat";
  private static final Duration INTERVAL = Duration.ofSeconds(30);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
  private static final int MAX_APP_NAME_LENGTH = 100;
  private static final int MAX_APPS = 200;

  private final CollectorProperties properties;
  private final AppStatusTracker tracker;
  private final HealthChecker healthChecker;
  private final AppLogFormats logFormats;
  private final Map<String, String> healthUrlsByApp;
  private final RestClient restClient;
  private final AtomicBoolean failing = new AtomicBoolean();
  private final AtomicBoolean appsExcludedReported = new AtomicBoolean();
  private final ScheduledExecutorService scheduler =
      Executors.newSingleThreadScheduledExecutor(
          Thread.ofPlatform().name("heartbeat").daemon().factory());

  HeartbeatSender(
      final CollectorProperties properties,
      final AppStatusTracker tracker,
      final HealthChecker healthChecker,
      final AppLogFormats logFormats,
      final RestClient.Builder builder) {
    this.properties = properties;
    this.tracker = tracker;
    this.healthChecker = healthChecker;
    this.logFormats = logFormats;
    this.healthUrlsByApp = properties.healthUrlsByApp();
    this.restClient =
        builder
            .baseUrl(properties.serverUrl())
            .defaultHeaders(
                headers -> LogSender.addToken(headers, properties.serverToken().strip()))
            .requestFactory(LogSender.requestFactory(READ_TIMEOUT))
            .build();
  }

  @Override
  public void run(final ApplicationArguments args) {
    log.info(
        "서버 신호 시작: {}초마다, 헬스 체크 앱: {}", INTERVAL.toSeconds(), healthUrlsByApp.keySet());
    scheduler.scheduleAtFixedRate(this::beat, 0, INTERVAL.toSeconds(), TimeUnit.SECONDS);
  }

  @Override
  public void destroy() {
    scheduler.shutdownNow();
  }

  void beat() {
    try {
      send(collect());
      if (failing.compareAndSet(true, false)) {
        log.warn("서버 신호 전송이 다시 됩니다");
      }
    } catch (final RuntimeException | Error e) {
      if (failing.compareAndSet(false, true)) {
        log.warn("서버 신호를 보내지 못했습니다. 다음 주기에 다시 보냅니다: {}", e.toString());
      }
    }
  }

  private Heartbeat collect() {
    final Map<String, Health> healthByApp = healthChecker.checkAll(healthUrlsByApp);
    final List<Heartbeat.App> apps = tracker.report(properties.logDirPath(), healthByApp);
    final List<Heartbeat.App> sendable = sendable(apps);
    if (sendable.size() < apps.size() && appsExcludedReported.compareAndSet(false, true)) {
      log.warn(
          "앱 이름이 {}자를 넘거나 앱이 {}개를 넘어 {}개는 신호에서 뺍니다",
          MAX_APP_NAME_LENGTH,
          MAX_APPS,
          apps.size() - sendable.size());
    }
    return new Heartbeat(properties.host(), sendable);
  }

  static List<Heartbeat.App> sendable(final List<Heartbeat.App> apps) {
    return apps.stream()
        .filter(app -> app.name().length() <= MAX_APP_NAME_LENGTH)
        .sorted(Comparator.comparing(Heartbeat.App::name))
        .limit(MAX_APPS)
        .toList();
  }

  private void send(final Heartbeat heartbeat) {
    final ResponseEntity<Heartbeat.Response> response;
    try {
      response =
          restClient
              .post()
              .uri(HEARTBEAT_PATH)
              .contentType(MediaType.APPLICATION_JSON)
              .body(heartbeat)
              .retrieve()
              .toEntity(Heartbeat.Response.class);
    } catch (final ResourceAccessException noResponse) {
      throw noResponse;
    } catch (final RestClientException responded) {
      logFormats.responded();
      throw responded;
    }
    try {
      logFormats.apply(formatByApp(response.getBody()));
    } finally {
      logFormats.responded();
    }
  }

  static Map<String, String> formatByApp(final Heartbeat.Response response) {
    final Map<String, String> formats = new LinkedHashMap<>();
    if (response == null || response.apps() == null) {
      return formats;
    }
    for (final Heartbeat.AppFormat app : response.apps()) {
      if (app != null
          && app.name() != null
          && app.logFormat() != null
          && !app.logFormat().isBlank()) {
        formats.put(app.name(), app.logFormat());
      }
    }
    return formats;
  }
}
