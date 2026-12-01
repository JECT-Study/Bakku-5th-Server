package com.ject.chat.application.event;

import java.util.Objects;

/**
 * CH-6 방 알림 설정이 실제로 다른 값으로 저장됐을 때만 발행한다. 동일 값 재요청은 저장·발행 없이 성공한다.
 * chat api listener가 커밋 뒤 이 변경을 #198 {@code ROOM_STATE_UPDATED(reason=NOTIFICATION_CHANGED)}·
 * {@code ROOM_SUMMARY_UPDATED}로 매핑해 요청 회원에게만 발행한다 (#210). chat 알림 변경 트랜잭션 안에서
 * 발행한다
 */
public record ChatRoomNotificationChanged(Long chatRoomId, Long memberId) {

    public ChatRoomNotificationChanged {
        Objects.requireNonNull(chatRoomId);
        Objects.requireNonNull(memberId);
    }
}
