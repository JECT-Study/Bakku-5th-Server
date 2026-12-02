package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * SEND 성공 뒤 이벤트 발행용 조회. {@code senderUserId}가 그 방의 현재 참여자가 아니면 CHAT_002
 */
public record GetChatMessageDeliveryQuery(
        Long messageId,
        Long senderUserId
) implements Query<ChatMessageDeliveryResult> {
    @Builder
    public GetChatMessageDeliveryQuery {
    }
}
