package io.monitor.server.service.notifications;

import io.monitor.server.dto.notifications.NotificationsChannelsDto;
import io.monitor.server.entity.NotificationChannelEntity;
import io.monitor.server.notification.NotificationMessages;
import io.monitor.server.notification.NotificationSender;
import io.monitor.server.repository.NotificationChannelQueryRepository;
import io.monitor.server.repository.NotificationChannelRepository;
import io.monitor.server.vo.notifications.NotificationsChannelsVo;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationsChannelsService {

  private static final Logger log = LoggerFactory.getLogger(NotificationsChannelsService.class);

  private final NotificationChannelRepository notificationChannelRepository;
  private final NotificationChannelQueryRepository notificationChannelQueryRepository;
  private final NotificationSender notificationSender;

  public NotificationsChannelsService(
      final NotificationChannelRepository notificationChannelRepository,
      final NotificationChannelQueryRepository notificationChannelQueryRepository,
      final NotificationSender notificationSender) {
    this.notificationChannelRepository = notificationChannelRepository;
    this.notificationChannelQueryRepository = notificationChannelQueryRepository;
    this.notificationSender = notificationSender;
  }

  public List<NotificationsChannelsVo.Get.Channel> findAll() {
    return notificationChannelQueryRepository.findAll().stream()
        .map(NotificationsChannelsVo.Get.Channel::from)
        .toList();
  }

  @Transactional
  public NotificationsChannelsDto.Post.Res create(final NotificationsChannelsDto.Post.Req req) {
    final NotificationChannelEntity channel = toEntity(req);
    if (!channel.hasSecret()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    return new NotificationsChannelsDto.Post.Res(
        notificationChannelRepository.save(channel).getId());
  }

  @Transactional
  public void update(final long id, final NotificationsChannelsDto.Put.Req req) {
    final NotificationChannelEntity channel = findForUpdate(id);
    final NotificationChannelEntity changed = toEntity(req.channel());
    if (!channel.canUpdate(changed)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    channel.update(changed);
  }

  @Transactional
  public void delete(final long id) {
    notificationChannelRepository.delete(findForUpdate(id));
  }

  public NotificationsChannelsDto.Post.Test.Res test(final long id) {
    final NotificationChannelEntity channel =
        notificationChannelRepository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    final NotificationSender.Result result =
        notificationSender.send(channel, NotificationMessages.test(channel.getLanguage()));
    log.info("테스트 알림: 채널 {} ({}), 성공 {}", id, channel.getType(), result.success());
    return new NotificationsChannelsDto.Post.Test.Res(result.success(), result.detail());
  }

  private NotificationChannelEntity findForUpdate(final long id) {
    return notificationChannelQueryRepository
        .findForUpdate(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  private static NotificationChannelEntity toEntity(final NotificationsChannelsDto.Post.Req req) {
    return NotificationChannelEntity.builder()
        .type(req.type())
        .name(req.name())
        .url(req.url())
        .botToken(req.botToken())
        .chatId(req.chatId())
        .language(req.language())
        .enabled(req.enabled())
        .newIssue(req.events().newIssue())
        .reopenedIssue(req.events().reopenedIssue())
        .collector(req.events().collector())
        .app(req.events().app())
        .build();
  }
}
