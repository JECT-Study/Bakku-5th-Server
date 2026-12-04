package com.ject.chat.application.dto;

/**
 * CH-2에만 쓰는 로그인 회원 본인의 노쇼 요약. user BC 계약 {@code NoShowSummary}를 chat 경계에서 변환한
 * 값이다 (#275, #282).
 *
 * @param confirmedCount 인정된 노쇼 수. 기록이 없으면 0
 * @param pendingCount   확인 중인 노쇼 수. 기록이 없으면 0
 */
public record ChatNoShowSummary(int confirmedCount, int pendingCount) {
}
