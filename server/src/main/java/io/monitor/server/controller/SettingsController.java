package io.monitor.server.controller;

import io.monitor.server.dto.SettingsDto;
import io.monitor.server.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/settings")
public class SettingsController {

  private final SettingsService settingsService;

  public SettingsController(final SettingsService settingsService) {
    this.settingsService = settingsService;
  }

  @GetMapping
  public SettingsDto.Get.Res find() {
    return settingsService.find();
  }

  @PutMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void save(@RequestBody @Valid final SettingsDto.Put.Req req) {
    settingsService.save(req);
  }
}
