package io.monitor.core.issue;

/**
 * 알람 대상 이슈 변화. 트랜잭션 커밋 후 처리하려면 {@code @TransactionalEventListener}로 받을 것.
 */
public record IssueDetectedEvent(Kind kind, long issueId, String serviceName, String title, long eventCount) {

    public enum Kind {
        /** 처음 보는 fingerprint */
        NEW,
        /** 해결 처리 후 재발생 */
        REGRESSED
    }
}
