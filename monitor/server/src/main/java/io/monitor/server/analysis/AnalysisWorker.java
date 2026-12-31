package io.monitor.server.analysis;

import io.monitor.server.entity.AnalysisEntity;
import io.monitor.server.repository.AnalysisQueryRepository;
import io.monitor.server.service.settings.SettingsAiService;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

// 분석을 한 번에 하나씩 뒤에서 실행한다. 사내 AI 서버는 동시에 여러 요청을 처리하기 어렵다
@Component
public class AnalysisWorker {

  private static final Logger log = LoggerFactory.getLogger(AnalysisWorker.class);
  private static final String THREAD_NAME = "analysis";

  private final AnalysisQueryRepository analysisQueryRepository;
  private final SettingsAiService settingsAiService;
  private final AnalysisAgent analysisAgent;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;
  private final Map<Long, Future<?>> tasks = new ConcurrentHashMap<>();
  private final ExecutorService executor =
      Executors.newSingleThreadExecutor(AnalysisWorker::newThread);

  public AnalysisWorker(
      final AnalysisQueryRepository analysisQueryRepository,
      final SettingsAiService settingsAiService,
      final AnalysisAgent analysisAgent,
      final TransactionTemplate transactionTemplate,
      final Clock clock) {
    this.analysisQueryRepository = analysisQueryRepository;
    this.settingsAiService = settingsAiService;
    this.analysisAgent = analysisAgent;
    this.transactionTemplate = transactionTemplate;
    this.clock = clock;
  }

  // 서버가 꺼지면서 멈춘 분석은 이어서 할 수 없다
  @EventListener(ApplicationReadyEvent.class)
  public void failInterrupted() {
    final long count =
        analysisQueryRepository.failUnfinished(AiException.INTERRUPTED, clock.instant());
    if (count > 0) {
      log.info("서버가 다시 시작되어 끝내지 못한 분석 {}건을 실패로 바꿨습니다", count);
    }
  }

  public void submit(final long id) {
    tasks.values().removeIf(Future::isDone);
    tasks.put(id, executor.submit(() -> run(id)));
  }

  public void cancel(final long id) {
    Optional.ofNullable(tasks.remove(id)).ifPresent(task -> task.cancel(true));
  }

  @PreDestroy
  public void shutdown() {
    executor.shutdownNow();
  }

  private void run(final long id) {
    try {
      final AiConfig config =
          settingsAiService
              .findConfig()
              .orElseThrow(() -> new AiException(AiException.NOT_CONFIGURED));
      update(id, analysis -> analysis.start(config.model()));
      final AnalysisRequest request = AnalysisRequest.from(find(id));
      final String result =
          analysisAgent.run(
              config, request, step -> update(id, analysis -> analysis.addStep(step)));
      update(id, analysis -> analysis.finish(result, clock.instant()));
      log.info("분석을 마쳤습니다: {}", id);
    } catch (final DeletedException e) {
      log.info("지워진 분석을 멈췄습니다: {}", id);
    } catch (final AiException e) {
      log.warn("분석하지 못했습니다: {}, {}", id, e.getMessage());
      fail(id, e.getMessage());
    } catch (final RuntimeException e) {
      log.warn("분석하지 못했습니다: {}", id, e);
      fail(id, AiException.INTERNAL);
    }
  }

  private AnalysisEntity find(final long id) {
    return transactionTemplate.execute(
        status -> analysisQueryRepository.findForUpdate(id).orElseThrow(DeletedException::new));
  }

  private void update(final long id, final Consumer<AnalysisEntity> change) {
    transactionTemplate.executeWithoutResult(
        status ->
            change.accept(
                analysisQueryRepository.findForUpdate(id).orElseThrow(DeletedException::new)));
  }

  private void fail(final long id, final String problem) {
    try {
      update(id, analysis -> analysis.fail(problem, clock.instant()));
    } catch (final RuntimeException e) {
      log.debug("실패를 기록하지 못했습니다: {}", id, e);
    }
  }

  private static Thread newThread(final Runnable task) {
    final Thread thread = new Thread(task, THREAD_NAME);
    thread.setDaemon(true);
    return thread;
  }

  private static final class DeletedException extends RuntimeException {}
}
