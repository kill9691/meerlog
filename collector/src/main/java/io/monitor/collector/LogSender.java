package io.monitor.collector;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class LogSender {

  private static final Logger log = LoggerFactory.getLogger(LogSender.class);
  private static final String LOGS_PATH = "/api/logs";
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);
  private static final Duration RETRY_DELAY = Duration.ofSeconds(3);
  private static final Pattern VALID_TOKEN = Pattern.compile("[!-~]+");

  private final CollectorProperties properties;
  private final RestClient restClient;
  private final AtomicBoolean tokenRejected = new AtomicBoolean();

  LogSender(final CollectorProperties properties, final RestClient.Builder builder) {
    this.properties = properties;
    this.restClient =
        builder
            .baseUrl(properties.serverUrl())
            .defaultHeaders(headers -> addToken(headers, properties.serverToken().strip()))
            .requestFactory(requestFactory(READ_TIMEOUT))
            .build();
  }

  void sendUntilDelivered(final String app, final List<LogEvent> events)
      throws InterruptedException {
    final LogBatch batch = new LogBatch(properties.host(), app, events);
    Optional<String> problem = send(batch);
    if (problem.isEmpty()) {
      return;
    }
    log.warn("서버로 보내지 못해 계속 다시 시도합니다: {}", problem.get());
    while (problem.isPresent()) {
      Thread.sleep(RETRY_DELAY);
      problem = send(batch);
    }
    log.warn("서버에 다시 연결됐습니다");
  }

  private Optional<String> send(final LogBatch batch) {
    try {
      restClient
          .post()
          .uri(LOGS_PATH)
          .contentType(MediaType.APPLICATION_JSON)
          .body(batch)
          .retrieve()
          .toBodilessEntity();
      tokenRejected.set(false);
      return Optional.empty();
    } catch (final HttpClientErrorException.BadRequest e) {
      log.warn("서버가 거절한 로그 {}건을 버립니다", batch.logs().size());
      return Optional.empty();
    } catch (final HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
      warnTokenRejectedOnce();
      return Optional.of(e.getStatusCode().toString());
    } catch (final RestClientException e) {
      return Optional.of(e.toString());
    }
  }

  private void warnTokenRejectedOnce() {
    if (tokenRejected.compareAndSet(false, true)) {
      log.warn("서버 토큰이 없거나 틀렸습니다. SERVER_TOKEN(collector.server-token)을 확인하세요");
    }
  }

  static void addToken(final HttpHeaders headers, final String token) {
    if (token.isEmpty()) {
      return;
    }
    if (!VALID_TOKEN.matcher(token).matches()) {
      throw new IllegalArgumentException("SERVER_TOKEN에 공백이나 쓸 수 없는 문자가 있습니다");
    }
    headers.setBearerAuth(token);
  }

  static JdkClientHttpRequestFactory requestFactory(final Duration readTimeout) {
    final HttpClient httpClient =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
    final JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(readTimeout);
    return factory;
  }
}
