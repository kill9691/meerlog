package io.monitor.server.notification;

import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.repository.NotificationChannelQueryRepository;
import io.monitor.server.service.SettingsService;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationDispatcher {

  private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
  private static final int QUEUE_SIZE = 1000;
  private static final String THREAD_NAME = "notification";

  private final NotificationChannelQueryRepository notificationChannelQueryRepository;
  private final SettingsService settingsService;
  private final NotificationSender notificationSender;
  private final NotificationRateLimiter notificationRateLimiter;
  private final ThreadPoolExecutor executor;

  public NotificationDispatcher(
      final NotificationChannelQueryRepository notificationChannelQueryRepository,
      final SettingsService settingsService,
      final NotificationSender notificationSender,
      final NotificationRateLimiter notificationRateLimiter) {
    this.notificationChannelQueryRepository = notificationChannelQueryRepository;
    this.settingsService = settingsService;
    this.notificationSender = notificationSender;
    this.notificationRateLimiter = notificationRateLimiter;
    this.executor =
        new ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(QUEUE_SIZE),
            NotificationDispatcher::newThread,
            (task, pool) -> log.warn("알림 대기열이 가득 차 알림을 버렸습니다"));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onIssue(final NotificationEvent.Issue event) {
    dispatch(event);
  }

  public void dispatch(final NotificationEvent event) {
    executor.execute(() -> deliver(event));
  }

  @PreDestroy
  public void shutdown() {
    executor.shutdownNow();
  }

  private void deliver(final NotificationEvent event) {
    try {
      final List<NotificationChannelEntity> channels =
          notificationChannelQueryRepository.findEnabled().stream()
              .filter(event::isSubscribedBy)
              .toList();
      if (channels.isEmpty()) {
        return;
      }
      final String publicUrl = settingsService.find().publicUrl();
      channels.forEach(channel -> deliver(event, channel, publicUrl));
    } catch (final RuntimeException e) {
      log.warn("알림을 보내지 못했습니다", e);
    }
  }

  private void deliver(
      final NotificationEvent event,
      final NotificationChannelEntity channel,
      final String publicUrl) {
    final NotificationRateLimiter.Decision decision =
        notificationRateLimiter.acquire(channel.getId());
    if (!decision.allowed()) {
      log.warn("알림 폭주 제한으로 건너뜀: 채널 {}, 생략 {}건", channel.getId(), decision.skipped());
      return;
    }
    final String text =
        NotificationMessages.withSkipped(
            NotificationMessages.text(event, channel.getLanguage(), publicUrl),
            decision.skipped(),
            channel.getLanguage());
    final NotificationSender.Result result = notificationSender.send(channel, text);
    if (result.success()) {
      log.debug("알림 전송: 채널 {}", channel.getId());
    } else {
      log.warn(
          "알림 전송 실패: 채널 {} ({}), {}", channel.getId(), channel.getType(), result.detail());
    }
  }

  private static Thread newThread(final Runnable task) {
    final Thread thread = new Thread(task, THREAD_NAME);
    thread.setDaemon(true);
    return thread;
  }
}
