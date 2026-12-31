package io.monitor.server.service;

import io.monitor.server.analysis.AnalysisWorker;
import io.monitor.server.dto.AnalysesDto;
import io.monitor.server.entity.AnalysisEntity;
import io.monitor.server.repository.AnalysisQueryRepository;
import io.monitor.server.repository.AnalysisRepository;
import io.monitor.server.service.settings.SettingsAiService;
import io.monitor.server.vo.AnalysesVo;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnalysesService {

  private static final int MAX_UNFINISHED = 10;

  private final AnalysisRepository analysisRepository;
  private final AnalysisQueryRepository analysisQueryRepository;
  private final IssuesService issuesService;
  private final SettingsAiService settingsAiService;
  private final AnalysisWorker analysisWorker;
  private final Clock clock;

  public AnalysesService(
      final AnalysisRepository analysisRepository,
      final AnalysisQueryRepository analysisQueryRepository,
      final IssuesService issuesService,
      final SettingsAiService settingsAiService,
      final AnalysisWorker analysisWorker,
      final Clock clock) {
    this.analysisRepository = analysisRepository;
    this.analysisQueryRepository = analysisQueryRepository;
    this.issuesService = issuesService;
    this.settingsAiService = settingsAiService;
    this.analysisWorker = analysisWorker;
    this.clock = clock;
  }

  public List<AnalysesVo.Get.Summary> findRecent(final AnalysesDto.Get.Req req) {
    return analysisQueryRepository.findRecent(req).stream()
        .map(AnalysesVo.Get.Summary::from)
        .toList();
  }

  public Optional<AnalysesVo.Get.Analysis> findById(final long id) {
    return analysisRepository.findById(id).map(AnalysesVo.Get.Analysis::from);
  }

  public AnalysesDto.Post.Res create(final AnalysesDto.Post.Req req) {
    if (settingsAiService.findConfig().isEmpty()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT);
    }
    if (req.issueId() != null && issuesService.findById(req.issueId()).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    if (analysisQueryRepository.countUnfinished() >= MAX_UNFINISHED) {
      throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
    }
    // 저장이 커밋된 뒤에 넘겨야 작업 스레드가 찾을 수 있다
    final long id =
        analysisRepository
            .save(
                AnalysisEntity.builder()
                    .issueId(req.issueId())
                    .question(req.question())
                    .hours(req.hours())
                    .language(req.language())
                    .timeZone(req.timeZone())
                    .status(AnalysisEntity.Status.QUEUED)
                    .createdAt(clock.instant())
                    .build())
            .getId();
    analysisWorker.submit(id);
    return new AnalysesDto.Post.Res(id);
  }

  public void delete(final long id) {
    if (!analysisRepository.existsById(id)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    analysisRepository.deleteById(id);
    analysisWorker.cancel(id);
  }
}
