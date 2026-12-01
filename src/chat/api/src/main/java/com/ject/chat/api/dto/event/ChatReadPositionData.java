package com.ject.chat.api.dto.event;

/**
 * {@code READ_POSITION_UPDATED} 이벤트 data (#202)
 *
 * @param readerUserId      읽음 처리를 수행한 회원 ID
 * @param lastReadMessageId 요청값이 아니라 실제 저장된 읽음 위치
 */
public record ChatReadPositionData(
        Long readerUserId,
        Long lastReadMessageId
) {
}
