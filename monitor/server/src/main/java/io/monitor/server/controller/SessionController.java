package io.monitor.server.controller;

import io.monitor.server.dto.SessionDto;
import io.monitor.server.security.LoginSession;
import io.monitor.server.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/session")
public class SessionController {

  private final SessionService sessionService;
  private final LoginSession loginSession;

  public SessionController(final SessionService sessionService, final LoginSession loginSession) {
    this.sessionService = sessionService;
    this.loginSession = loginSession;
  }

  @GetMapping
  public SessionDto.Get.Res find(
      final HttpServletRequest request, final HttpServletResponse response) {
    loginSession.sendCsrfToken(request, response);
    return sessionService.find(LoginSession.isLoggedIn());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void login(
      @RequestBody @Valid final SessionDto.Post.Req req,
      final HttpServletRequest request,
      final HttpServletResponse response) {
    loginSession.start(sessionService.login(req), request, response);
  }

  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(final HttpServletRequest request, final HttpServletResponse response) {
    loginSession.end(request, response);
  }
}
