package com.ject.user.application.query;

import com.ject.user.application.dto.MemberUsageStatus;

/**
 * 다른 BC가 로그인 회원 본인의 이용 상태를 조회하는 계약. 채팅 이용 제한 안내(E5-5) · 채팅방 상세(CH-2)에서 쓴다 (#275).
 * 제한 여부만 필요하면 {@link MemberRestrictionQuery}를 쓴다.
 */
public interface MemberUsageStatusQuery {

    /**
     * 본인에게만 주는 값이라 조회하는 회원 자신의 id로만 호출한다. 해제 일시가 지난 제한은 제한이 아닌 것으로 본다.
     *
     * @throws com.ject.user.domain.exception.MemberNotFoundException 없는 회원 · 탈퇴한 회원 id일 때 (MEMBER_201)
     */
    MemberUsageStatus getUsageStatus(Long memberId);
}
