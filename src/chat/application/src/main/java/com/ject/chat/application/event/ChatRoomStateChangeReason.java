package com.ject.chat.application.event;

/**
 * #277 {@code ROOM_STATE_UPDATED} 상태 변경 의미 이벤트의 원인. 약속 제안·철회·거절은 현재 CH-2 상태
 * 판정값을 바꾸지 않아 포함하지 않는다
 */
public enum ChatRoomStateChangeReason {
    APPOINTMENT_CHANGED,
    EXCHANGE_STATE_CHANGED,
    POST_UPDATED
}
