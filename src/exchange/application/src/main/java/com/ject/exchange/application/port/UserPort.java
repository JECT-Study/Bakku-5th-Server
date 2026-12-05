package com.ject.exchange.application.port;

import com.ject.exchange.application.dto.dto.UserInfo;

import java.util.List;

public interface UserPort {
    /**
     * 여러 회원의 정보를 한 번에 조회한다.
     * 없는 회원 ID는 결과에서 빠진다 (예외를 던지지 않는다). 순서는 보장하지 않는다
     */
    List<UserInfo> findAllByIds(List<Long> userIds);

    /**
     * 두 회원 중 한쪽이라도 상대를 차단했는지 (양방향, C-09-2). 회원이 없으면 false
     */
    boolean isBlocked(Long memberId, Long otherMemberId);

    /**
     * 회원이 이용 제한 중인지 (P-05-01). 해제 일시가 지난 제한은 제한이 아닌 것으로 본다.
     */
    boolean isRestricted(Long memberId);
}
