package com.ject.chat.api.dto.event;

/**
 * {@code ROOM_REMOVED} 이벤트를 만든 원인 (#198). #210은 명시적 CH-7 나가기의
 * {@code MEMBER_LEFT}만 발행하고, {@code BLOCKED_COUNTERPART}는 #198 계약에만 존재한다
 */
public enum ChatRoomRemovedReason {
    MEMBER_LEFT,
    BLOCKED_COUNTERPART
}
