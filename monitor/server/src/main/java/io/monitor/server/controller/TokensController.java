package io.monitor.server.controller;

import io.monitor.server.dto.TokensDto;
import io.monitor.server.service.TokensService;
import io.monitor.server.vo.TokensVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tokens")
public class TokensController {

  private final TokensService tokensService;

  public TokensController(final TokensService tokensService) {
    this.tokensService = tokensService;
  }

  @GetMapping
  public List<TokensVo.Get.Token> findRecent() {
    return tokensService.findRecent();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TokensDto.Post.Res create(@RequestBody @Valid final TokensDto.Post.Req req) {
    return tokensService.create(req);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable final long id) {
    tokensService.delete(id);
  }
}
