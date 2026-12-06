package com.ject.chat.application.dto;

import java.time.Instant;

/**
 * CH-2에만 쓰는 로그인 회원 본인의 이용 상태. user BC 계약 {@code MemberUsageStatus}를 chat 경계에서 변환한
 * 값이다. 상대 회원 정보에는 담지 않는다 (#275, #282).
 *
 * @param noShow          본인의 노쇼 요약
 * @param warningCount    본인의 위반 경고 누적 횟수
 * @param restrictedUntil 본인의 기간 이용 제한 해제 일시. 제한 중이 아니면 null
 */
public record ChatMemberUsageStatus(ChatNoShowSummary noShow, int warningCount, Instant restrictedUntil) {
}
