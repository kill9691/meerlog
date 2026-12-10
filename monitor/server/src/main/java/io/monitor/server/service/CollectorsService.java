package io.monitor.server.service;

import io.monitor.server.CollectorImageProperties;
import io.monitor.server.dto.CollectorsDto;
import io.monitor.server.entity.CollectorAppEntity;
import io.monitor.server.entity.CollectorEntity;
import io.monitor.server.repository.CollectorQueryRepository;
import io.monitor.server.repository.CollectorRepository;
import io.monitor.server.vo.CollectorsVo;
import java.util.List;
import java.util.Optional;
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
  private final CollectorImageProperties collectorImageProperties;

  public CollectorsService(
      final CollectorRepository collectorRepository,
      final CollectorQueryRepository collectorQueryRepository,
      final CollectorImageProperties collectorImageProperties) {
    this.collectorRepository = collectorRepository;
    this.collectorQueryRepository = collectorQueryRepository;
    this.collectorImageProperties = collectorImageProperties;
  }

  public List<CollectorsVo.Get.Collector> findAll() {
    return collectorQueryRepository.findAllWithApps().stream()
        .map(CollectorsVo.Get.Collector::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public Optional<CollectorsVo.Get.CollectorWithToken> findById(final long id) {
    return collectorRepository.findById(id).map(this::toDetail);
  }

  public Optional<Long> findIdByToken(final String token) {
    return collectorQueryRepository.findIdByToken(token);
  }

  @Transactional
  public CollectorsVo.Get.CollectorWithToken create(final CollectorsDto.Post.Req req) {
    final CollectorEntity collector = toBuilder(req).token(TokensService.randomToken()).build();
    return toDetail(saveWithUniqueName(collector));
  }

  @Transactional
  public void update(final long id, final CollectorsDto.Put.Req req) {
    final CollectorEntity collector = findForUpdate(id);
    collector.update(toBuilder(req.collector()).build());
    saveWithUniqueName(collector);
  }

  @Transactional
  public void delete(final long id) {
    collectorRepository.delete(findForUpdate(id));
  }

  private CollectorsVo.Get.CollectorWithToken toDetail(final CollectorEntity collector) {
    return CollectorsVo.Get.CollectorWithToken.from(
        collector, collectorImageProperties.collectorImage());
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

  private static CollectorEntity.CollectorEntityBuilder toBuilder(
      final CollectorsDto.Post.Req req) {
    return CollectorEntity.builder()
        .name(req.name())
        .serverUrl(req.serverUrl())
        .logCharset(req.logCharset())
        .timeZone(req.timeZone())
        .apps(req.apps().stream().map(CollectorsService::toEntity).toList());
  }

  private static CollectorAppEntity toEntity(final CollectorsDto.Post.App app) {
    return CollectorAppEntity.builder()
        .name(app.name())
        .logDir(app.logDir().replaceAll(TRAILING_SEPARATORS, ""))
        .healthUrl(app.healthUrl())
        .logFormat(app.logFormat())
        .build();
  }
}
