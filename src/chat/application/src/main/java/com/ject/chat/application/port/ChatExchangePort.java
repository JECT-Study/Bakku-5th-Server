package com.ject.chat.application.port;

import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;

/**
 * exchange BC의 교환 · 약속 상태를 조회하고 변경을 요청하는 Port
 */
public interface ChatExchangePort {

    /**
     * 채팅방 상세 판정에 필요한 교환 상태를 조회한다
     *
     * @param exchangeId 이 방에 연결된 교환 ID
     * @param viewerId   조회 회원 ID
     */
    ChatExchangeState getExchangeState(Long exchangeId, Long viewerId);

    /**
     * 참여자 퇴장 시 잠금 아래 약속·교환 상태를 재판정하도록 exchange에 요청한다 (CH-7, #183)
     *
     * @param exchangeId      이 방에 연결된 교환 ID
     * @param leavingMemberId 나가는 회원 ID
     */
    ChatLeaveExchangeResult leave(Long exchangeId, Long leavingMemberId);
}
