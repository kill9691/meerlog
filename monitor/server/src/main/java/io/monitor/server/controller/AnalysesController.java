package io.monitor.server.controller;

import io.monitor.server.dto.AnalysesDto;
import io.monitor.server.service.AnalysesService;
import io.monitor.server.vo.AnalysesVo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/analyses")
public class AnalysesController {

  private static final String DEFAULT_LIMIT = "50";
  private static final int MAX_LIMIT = 200;

  private final AnalysesService analysesService;

  public AnalysesController(final AnalysesService analysesService) {
    this.analysesService = analysesService;
  }

  @GetMapping
  public List<AnalysesVo.Get.Summary> findRecent(
      @RequestParam(required = false) final Long issueId,
      @RequestParam(defaultValue = DEFAULT_LIMIT) @Min(1) @Max(MAX_LIMIT) final int limit) {
    return analysesService.findRecent(new AnalysesDto.Get.Req(issueId, limit));
  }

  @GetMapping("/{id}")
  public ResponseEntity<AnalysesVo.Get.Analysis> findById(@PathVariable final long id) {
    return ResponseEntity.of(analysesService.findById(id));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public AnalysesDto.Post.Res create(@RequestBody @Valid final AnalysesDto.Post.Req req) {
    return analysesService.create(req);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable final long id) {
    analysesService.delete(id);
  }
}
