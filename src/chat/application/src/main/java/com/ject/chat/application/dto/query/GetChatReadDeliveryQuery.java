package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatReadDeliveryResult;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * 읽음 처리로 읽음 위치가 실제로 전진한 뒤 이벤트 발행용 조회 (#202)
 *
 * @param readerMemberId 읽음 처리를 수행한 회원. CONNECT Principal의 회원 ID만 쓴다
 */
public record GetChatReadDeliveryQuery(
        Long chatRoomId,
        Long readerMemberId
) implements Query<ChatReadDeliveryResult> {
    @Builder
    public GetChatReadDeliveryQuery {
    }
}
