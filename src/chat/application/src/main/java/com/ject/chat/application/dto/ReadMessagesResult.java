package com.ject.chat.application.dto;

/**
 * CH-5 메시지 읽음 처리 결과
 *
 * @param lastReadMessageId 실제 저장된 읽음 위치. 요청값이 아니라 저장값이다
 * @param unreadCount       저장 위치 기준 해당 채팅방의 안 읽은 수
 * @param advanced          읽음 위치가 이번 요청으로 실제로 전진했는지 (#202). 동일·역순 요청은 false
 */
public record ReadMessagesResult(
        Long chatRoomId,
        Long lastReadMessageId,
        Integer unreadCount,
        boolean advanced
) {
}
