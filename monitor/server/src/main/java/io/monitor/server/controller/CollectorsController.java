package io.monitor.server.controller;

import io.monitor.server.dto.CollectorsDto;
import io.monitor.server.service.CollectorsService;
import io.monitor.server.vo.CollectorsVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/collectors")
public class CollectorsController {

  private final CollectorsService collectorsService;

  public CollectorsController(final CollectorsService collectorsService) {
    this.collectorsService = collectorsService;
  }

  @GetMapping
  public List<CollectorsVo.Get.Collector> findAll() {
    return collectorsService.findAll();
  }

  @GetMapping("/{id}")
  public ResponseEntity<CollectorsVo.Get.CollectorWithToken> findById(@PathVariable final long id) {
    return ResponseEntity.of(collectorsService.findById(id));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CollectorsVo.Get.CollectorWithToken create(
      @RequestBody @Valid final CollectorsDto.Post.Req req) {
    return collectorsService.create(req);
  }

  @PutMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void update(
      @PathVariable final long id, @RequestBody @Valid final CollectorsDto.Put.Req req) {
    collectorsService.update(id, req);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable final long id) {
    collectorsService.delete(id);
  }
}
