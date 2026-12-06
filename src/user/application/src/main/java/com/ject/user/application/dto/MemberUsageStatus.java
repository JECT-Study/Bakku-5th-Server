package com.ject.user.application.dto;

import java.time.Instant;

/**
 * 다른 BC에 주는 회원 본인의 이용 상태. 채팅 이용 제한 안내(E5-5) · 채팅방 상세(CH-2)에 쓴다.
 * 본인에게만 보여주는 값이라 상대 회원 정보에는 담지 않는다 (#275).
 *
 * @param noShow          인정 · 확인 중 노쇼 수. 기록이 없으면 둘 다 0
 * @param warningCount    위반 경고 누적 횟수 (A-03-1). 신고가 경고로 처리된 건수이고 경고가 취소되면 줄어든다
 * @param restrictedUntil 기간 이용 제한 해제 일시, 제한 중이 아니면 null (P-05-01)
 */
public record MemberUsageStatus(NoShowSummary noShow, int warningCount, Instant restrictedUntil) {
}
