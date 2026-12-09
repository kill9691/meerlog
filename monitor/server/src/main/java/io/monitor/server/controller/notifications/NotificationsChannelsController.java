package io.monitor.server.controller.notifications;

import io.monitor.server.dto.notifications.NotificationsChannelsDto;
import io.monitor.server.service.notifications.NotificationsChannelsService;
import io.monitor.server.vo.notifications.NotificationsChannelsVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications/channels")
public class NotificationsChannelsController {

  private final NotificationsChannelsService notificationsChannelsService;

  public NotificationsChannelsController(
      final NotificationsChannelsService notificationsChannelsService) {
    this.notificationsChannelsService = notificationsChannelsService;
  }

  @GetMapping
  public List<NotificationsChannelsVo.Get.Channel> findAll() {
    return notificationsChannelsService.findAll();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public NotificationsChannelsDto.Post.Res create(
      @RequestBody @Valid final NotificationsChannelsDto.Post.Req req) {
    return notificationsChannelsService.create(req);
  }

  @PutMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void update(
      @PathVariable final long id,
      @RequestBody @Valid final NotificationsChannelsDto.Put.Req req) {
    notificationsChannelsService.update(id, req);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable final long id) {
    notificationsChannelsService.delete(id);
  }

  @PostMapping("/{id}/test")
  public NotificationsChannelsDto.Post.Test.Res test(@PathVariable final long id) {
    return notificationsChannelsService.test(id);
  }
}
