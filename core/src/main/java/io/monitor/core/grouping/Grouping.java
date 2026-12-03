package io.monitor.core.grouping;

/**
 * 에러 1건의 그룹핑 결과.
 *
 * @param fingerprint SHA-256 hex (64자)
 * @param title       이슈 제목 (예외 타입 + 메시지 첫 줄, 예외가 없으면 로그 본문 첫 줄)
 * @param culprit     원인 위치 추정 (자사 패키지 첫 프레임 "class#method"), 없으면 null
 */
public record Grouping(String fingerprint, String title, String culprit) {
}
