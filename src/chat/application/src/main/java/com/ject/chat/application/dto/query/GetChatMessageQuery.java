package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * CH-4 응답 조립용 단건 조회. 조회 회원({@code viewerId})이 그 방의 현재 참여자가 아니면 CHAT_002
 */
public record GetChatMessageQuery(
        Long messageId,
        Long viewerId
) implements Query<ChatMessageResult> {
    @Builder
    public GetChatMessageQuery {
    }
}
