package com.ject.common.event.chat;

import java.time.Instant;

/**
 * 채팅방 나가기 (E-09-1). 받는 쪽(알림)은 커밋 뒤 나간 회원의 그 방 알림을 알림 목록에서 지운다 (X-01-1).
 * 나간 방은 다시 들어올 수 없어서 누를 수 없는 알림을 남기지 않는다.
 */
public record ChatRoomLeft(Long chatRoomId, Long memberId, Instant leftAt) {
}
