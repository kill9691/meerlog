package io.monitor.core.detect;

import io.monitor.core.clickhouse.EpochNanos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;

/**
 * 폴링 탐지 루프.
 *
 * <pre>
 * 매 주기:
 *   from = cursor - lookback,  to = now
 *   [from, to) 에러를 keyset 페이지로 끝까지 읽으며 페이지마다 IssueIngestService.ingest (트랜잭션)
 *   다 읽으면 cursor = to, lookback 밖의 처리 키 정리
 * </pre>
 *
 * 실패하면 커서를 움직이지 않으므로 다음 주기에 같은 구간을 다시 읽고, 처리 키로 중복이 걸러진다.
 */
@Component
@ConditionalOnBooleanProperty(name = "monitor.detector.enabled", matchIfMissing = true)
public class IssueDetector {

    static final String CURSOR_NAME = "issue-detector";

    private static final Logger log = LoggerFactory.getLogger(IssueDetector.class);

    public record RunResult(int scanned, int fresh, int newIssues, int regressions, int pages) {
    }

    private final DetectorProperties props;
    private final ErrorEventReader reader;
    private final IssueIngestService ingest;
    private final PollStateStore state;
    private final Clock clock;

    public IssueDetector(DetectorProperties props, ErrorEventReader reader, IssueIngestService ingest,
                         PollStateStore state, Clock clock) {
        this.props = props;
        this.reader = reader;
        this.ingest = ingest;
        this.state = state;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${monitor.detector.interval:10s}", initialDelayString = "5s")
    void scheduled() {
        try {
            RunResult r = runOnce();
            if (r.fresh() > 0) {
                log.info("detector: scanned={} fresh={} newIssues={} regressions={} pages={}",
                        r.scanned(), r.fresh(), r.newIssues(), r.regressions(), r.pages());
            }
        } catch (Exception e) {
            log.warn("detector run failed, will retry next interval: {}", e.toString(), e);
        }
    }

    public RunResult runOnce() {
        long now = EpochNanos.of(clock.instant());
        long cursor = state.cursor(CURSOR_NAME).orElse(now - EpochNanos.of(props.initialBackfill()));
        long from = cursor - EpochNanos.of(props.lookback());
        long to = now;

        int scanned = 0, fresh = 0, newIssues = 0, regressions = 0, pages = 0;
        ErrorEventReader.Position after = null;
        while (true) {
            List<ErrorEvent> page = reader.readPage(from, to, after, props.batchSize());
            if (page.isEmpty()) {
                break;
            }
            IssueIngestService.Result r = ingest.ingest(page);
            pages++;
            scanned += r.received();
            fresh += r.fresh();
            newIssues += r.newIssues();
            regressions += r.regressions();

            ErrorEvent last = page.getLast();
            after = new ErrorEventReader.Position(last.timestampNanos(), last.eventKey());
            if (page.size() < props.batchSize()) {
                break;
            }
        }

        state.advanceCursor(CURSOR_NAME, to);
        // 다음 주기의 from(= to - lookback)은 이번 from 이후이므로 from 이전 키는 다시 볼 일이 없다
        state.pruneProcessedBefore(from);
        return new RunResult(scanned, fresh, newIssues, regressions, pages);
    }
}
