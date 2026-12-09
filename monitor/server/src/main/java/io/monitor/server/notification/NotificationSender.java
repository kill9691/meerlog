package io.monitor.server.notification;

import io.monitor.server.NotificationProperties;
import io.monitor.server.entity.NotificationChannelEntity;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class NotificationSender {

  private static final Duration TIMEOUT = Duration.ofSeconds(5);
  private static final String CONTENT_TYPE = "application/json; charset=UTF-8";
  private static final String TIMEOUT_DETAIL = "timeout";
  private static final String CONNECTION_FAILED_DETAIL = "connection failed";
  private static final String HTTP_DETAIL_PREFIX = "HTTP ";
  private static final int SUCCESS_MIN = 200;
  private static final int SUCCESS_MAX = 299;
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final HttpClient client;
  private final String telegramApiUrl;

  public NotificationSender(final NotificationProperties properties) {
    this.client =
        HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    this.telegramApiUrl = properties.telegramApiUrl();
  }

  public Result send(final NotificationChannelEntity channel, final String text) {
    final CompletableFuture<HttpResponse<Void>> response;
    try {
      response = client.sendAsync(request(channel, text), HttpResponse.BodyHandlers.discarding());
    } catch (final IllegalArgumentException e) {
      return Result.failed(CONNECTION_FAILED_DETAIL);
    }
    try {
      return resultOf(response.get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS).statusCode());
    } catch (final TimeoutException e) {
      response.cancel(true);
      return Result.failed(TIMEOUT_DETAIL);
    } catch (final ExecutionException e) {
      return failureOf(e.getCause());
    } catch (final InterruptedException e) {
      response.cancel(true);
      Thread.currentThread().interrupt();
      return Result.failed(CONNECTION_FAILED_DETAIL);
    }
  }

  private HttpRequest request(final NotificationChannelEntity channel, final String text) {
    return HttpRequest.newBuilder(uriOf(channel))
        .timeout(TIMEOUT)
        .header("Content-Type", CONTENT_TYPE)
        .POST(HttpRequest.BodyPublishers.ofString(body(channel, text), StandardCharsets.UTF_8))
        .build();
  }

  private static Result resultOf(final int status) {
    if (status >= SUCCESS_MIN && status <= SUCCESS_MAX) {
      return Result.ok();
    }
    return Result.failed(HTTP_DETAIL_PREFIX + status);
  }

  private static Result failureOf(final Throwable cause) {
    if (cause instanceof HttpTimeoutException) {
      return Result.failed(TIMEOUT_DETAIL);
    }
    return Result.failed(CONNECTION_FAILED_DETAIL);
  }

  private URI uriOf(final NotificationChannelEntity channel) {
    if (channel.getType() == NotificationChannelEntity.Type.TELEGRAM) {
      return URI.create(telegramApiUrl + "/bot" + channel.getBotToken() + "/sendMessage");
    }
    return URI.create(channel.getUrl());
  }

  static String body(final NotificationChannelEntity channel, final String text) {
    final Map<String, Object> body = new LinkedHashMap<>();
    switch (channel.getType()) {
      case SLACK, GOOGLE_CHAT -> body.put("text", text);
      case DISCORD -> body.put("content", text);
      case TELEGRAM -> {
        body.put("chat_id", channel.getChatId());
        body.put("text", text);
        body.put("disable_web_page_preview", true);
      }
    }
    return JSON.writeValueAsString(body);
  }

  public record Result(boolean success, String detail) {

    static Result ok() {
      return new Result(true, null);
    }

    static Result failed(final String detail) {
      return new Result(false, detail);
    }
  }
}
