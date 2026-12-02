package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * 서버(SYSTEM·CARD) 메시지 변경 커밋 뒤 발행용 조회. {@link GetChatMessageDeliveryQuery}와 달리 발신자
 * 검증이 없고, 메시지의 방을 기준으로 현재 참여자(leftAt == null)만 수신자로 반환한다 (#204)
 */
public record GetServerChatMessageDeliveryQuery(
        Long messageId
) implements Query<ChatMessageDeliveryResult> {
    @Builder
    public GetServerChatMessageDeliveryQuery {
    }
}
