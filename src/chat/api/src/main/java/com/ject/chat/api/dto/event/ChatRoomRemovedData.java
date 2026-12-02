package com.ject.chat.api.dto.event;

/**
 * {@code ROOM_REMOVED} 이벤트 data (#198, #210)
 *
 * @param reason 방이 목록에서 제외된 원인
 */
public record ChatRoomRemovedData(
        ChatRoomRemovedReason reason
) {
}
