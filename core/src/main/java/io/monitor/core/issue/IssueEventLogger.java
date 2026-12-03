package io.monitor.core.issue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** 알람 채널이 붙기 전(5-4)까지 이슈 변화를 로그로 남긴다 */
@Component
class IssueEventLogger {

    private static final Logger log = LoggerFactory.getLogger(IssueEventLogger.class);

    @TransactionalEventListener
    void on(IssueDetectedEvent event) {
        log.info("[issue {}] #{} {} — {} (count={})",
                event.kind(), event.issueId(), event.serviceName(), event.title(), event.eventCount());
    }
}
