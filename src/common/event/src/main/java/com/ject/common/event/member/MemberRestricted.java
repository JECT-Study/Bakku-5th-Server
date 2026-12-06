package com.ject.common.event.member;

import java.time.Instant;

/**
 * 운영자가 회원의 서비스 이용을 막음 (PM 12/02 요청 4). 제한된 회원의 확정 약속을 취소하는 데 쓴다.
 * 제한이 풀릴 때는 취소한 약속을 되살리지 않으므로 알리지 않는다.
 *
 * @param restrictedUntil 기간 제한이 풀리는 시각, 영구 정지면 null
 * @param permanent       영구 정지면 true, 기간 이용 제한이면 false
 * @param restrictedAt    조치한 시각
 */
public record MemberRestricted(Long memberId, Instant restrictedUntil, boolean permanent, Instant restrictedAt) {
}
