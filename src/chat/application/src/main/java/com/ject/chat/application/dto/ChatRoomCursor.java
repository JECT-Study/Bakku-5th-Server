package com.ject.chat.application.dto;

import java.time.Instant;

/**
 * CH-1 채팅 목록 커서. 정렬 기준인 마지막 메시지 시각·ID를 함께 담아 동일 시각 경계를 안정화한다
 *
 * @param lastMessageCreatedAt 이전 페이지 마지막 행의 마지막 메시지 시각
 * @param lastMessageId        이전 페이지 마지막 행의 마지막 메시지 ID (tie-breaker)
 */
public record ChatRoomCursor(Instant lastMessageCreatedAt, Long lastMessageId) {

    public ChatRoomCursor {
        if (lastMessageCreatedAt == null || lastMessageId == null) {
            throw new IllegalArgumentException("커서는 마지막 메시지 시각과 ID를 함께 가져야 합니다.");
        }
        if (lastMessageId <= 0) {
            throw new IllegalArgumentException("커서의 마지막 메시지 ID는 양수여야 합니다.");
        }
    }
}
