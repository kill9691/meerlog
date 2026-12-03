package io.monitor.core.issue;

public enum IssueStatus {
    /** 처리 필요 */
    UNRESOLVED,
    /** 해결 처리됨. 해결 시각 이후 같은 에러가 나면 재발로 UNRESOLVED 복귀 */
    RESOLVED,
    /** 무시. 집계는 계속하지만 알람 없음 */
    IGNORED
}
