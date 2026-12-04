package io.monitor.server.service;

import io.monitor.server.dto.CollectorsDto;
import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.repository.CollectorQueryRepository;
import io.monitor.server.repository.CollectorRepository;
import io.monitor.server.vo.CollectorsVo;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CollectorsService {

  private static final String TRAILING_SEPARATORS = "(?<!^|^[A-Za-z]:)[/\\\\]+$";

  private final CollectorRepository collectorRepository;
  private final CollectorQueryRepository collectorQueryRepository;

  public CollectorsService(
      final CollectorRepository collectorRepository,
      final CollectorQueryRepository collectorQueryRepository) {
    this.collectorRepository = collectorRepository;
    this.collectorQueryRepository = collectorQueryRepository;
  }

  public List<CollectorsVo.Get.Collector> findAll() {
    return collectorQueryRepository.findAllWithApps().stream()
        .map(CollectorsVo.Get.Collector::from)
        .toList();
  }

  @Transactional
  public CollectorsVo.Get.Collector create(final CollectorsDto.Post.Req req) {
    return CollectorsVo.Get.Collector.from(saveWithUniqueName(toEntity(req)));
  }

  @Transactional
  public void update(final long id, final CollectorsDto.Put.Req req) {
    final CollectorEntity collector = findForUpdate(id);
    collector.update(toEntity(req.collector()));
    saveWithUniqueName(collector);
  }

  @Transactional
  public void delete(final long id) {
    collectorRepository.delete(findForUpdate(id));
  }

  private CollectorEntity findForUpdate(final long id) {
    return collectorQueryRepository
        .findForUpdate(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  private CollectorEntity saveWithUniqueName(final CollectorEntity collector) {
    try {
      return collectorRepository.saveAndFlush(collector);
    } catch (final DataIntegrityViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, null, e);
    }
  }

  private static CollectorEntity toEntity(final CollectorsDto.Post.Req req) {
    return CollectorEntity.builder()
        .name(req.name())
        .serverUrl(req.serverUrl())
        .logCharset(req.logCharset())
        .timeZone(req.timeZone())
        .apps(req.apps().stream().map(CollectorsService::toEntity).toList())
        .build();
  }

  private static CollectorAppEntity toEntity(final CollectorsDto.Post.App app) {
    return CollectorAppEntity.builder()
        .name(app.name())
        .logDir(app.logDir().replaceAll(TRAILING_SEPARATORS, ""))
        .build();
  }
}
