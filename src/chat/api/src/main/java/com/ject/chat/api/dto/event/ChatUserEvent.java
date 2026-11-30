package com.ject.chat.api.dto.event;

import java.time.OffsetDateTime;

/**
 * 회원 전역 user destination({@code /user/queue/chat-rooms})으로 보내는 이벤트 봉투 (#202)
 *
 * @param eventId    UUID v7
 * @param occurredAt Asia/Seoul offset 시각
 */
public record ChatUserEvent<T>(
        String eventId,
        ChatUserEventType type,
        OffsetDateTime occurredAt,
        Long chatRoomId,
        T data
) {
}
