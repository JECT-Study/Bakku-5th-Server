package com.ject.chat.api.dto.event;

/**
 * {@code ROOM_STATE_UPDATED} 이벤트를 만든 원인 (#198). #210은
 * {@code NOTIFICATION_CHANGED}·{@code PARTICIPANT_STATUS_CHANGED}만 발행하고, 나머지는 #198 계약에만
 * 존재한다
 */
public enum ChatRoomStateReason {
    MESSAGE_CREATED,
    APPOINTMENT_CHANGED,
    EXCHANGE_STATE_CHANGED,
    POST_UPDATED,
    NOTIFICATION_CHANGED,
    PARTICIPANT_STATUS_CHANGED
}
