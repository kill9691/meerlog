package io.monitor.server.controller.settings;

import io.monitor.server.dto.settings.SettingsAiDto;
import io.monitor.server.service.settings.SettingsAiService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/settings/ai")
public class SettingsAiController {

  private final SettingsAiService settingsAiService;

  public SettingsAiController(final SettingsAiService settingsAiService) {
    this.settingsAiService = settingsAiService;
  }

  @GetMapping
  public SettingsAiDto.Get.Res find() {
    return settingsAiService.find();
  }

  @PutMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void save(@RequestBody @Valid final SettingsAiDto.Put.Req req) {
    settingsAiService.save(req);
  }

  @PostMapping("/test")
  public SettingsAiDto.Post.Test.Res test() {
    return settingsAiService.test();
  }
}
