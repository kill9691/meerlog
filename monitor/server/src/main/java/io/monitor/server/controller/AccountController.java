package io.monitor.server.controller;

import io.monitor.server.dto.AccountDto;
import io.monitor.server.security.LoginSession;
import io.monitor.server.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/account")
public class AccountController {

  private final AccountService accountService;
  private final LoginSession loginSession;

  public AccountController(final AccountService accountService, final LoginSession loginSession) {
    this.accountService = accountService;
    this.loginSession = loginSession;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void create(
      @RequestBody @Valid final AccountDto.Post.Req req,
      final HttpServletRequest request,
      final HttpServletResponse response) {
    loginSession.start(accountService.create(req), request, response);
  }

  @PutMapping("/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(
      @RequestBody @Valid final AccountDto.Put.Password.Req req,
      final HttpServletRequest request,
      final HttpServletResponse response) {
    loginSession.start(accountService.changePassword(req), request, response);
  }
}
