package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatRoomStateDeliveryResult;
import com.ject.common.core.cqrs.query.Query;

import java.util.List;

/**
 * #277 방 상태 변경 발행 대상 조회. 방이 없으면 CHAT_001. 조회 시점에 {@code leftAt == null}인 현재
 * 참여자만 돌려준다
 */
public record GetChatRoomStateDeliveriesQuery(Long chatRoomId) implements Query<List<ChatRoomStateDeliveryResult>> {
}
