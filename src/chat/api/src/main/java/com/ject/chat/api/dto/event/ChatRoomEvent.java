package com.ject.chat.api.dto.event;

import java.time.OffsetDateTime;

/**
 * 채팅방 user destination({@code /user/queue/chat-rooms/{chatRoomId}})으로 보내는 이벤트 봉투 (#198)
 *
 * @param eventId    UUID v7
 * @param occurredAt Asia/Seoul offset 시각
 */
public record ChatRoomEvent<T>(
        String eventId,
        ChatRoomEventType type,
        OffsetDateTime occurredAt,
        Long chatRoomId,
        T data
) {
}
