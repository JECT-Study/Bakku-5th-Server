package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatRoomRealtimeDeliveryResult;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * 의미 이벤트 발행을 위해 회원 한 명 기준 CH-1 목록 행·총 안 읽은 수 스냅샷을 조회한다 (#210)
 *
 * @param viewerMemberId 스냅샷을 받을 회원. 본인이 현재 참여 중이고 차단 제외 조건을 통과한 방만 조립한다
 */
public record GetChatRoomRealtimeDeliveryQuery(
        Long chatRoomId,
        Long viewerMemberId
) implements Query<ChatRoomRealtimeDeliveryResult> {
    @Builder
    public GetChatRoomRealtimeDeliveryQuery {
    }
}
