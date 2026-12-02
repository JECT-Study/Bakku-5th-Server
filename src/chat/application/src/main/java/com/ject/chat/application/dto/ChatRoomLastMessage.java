package com.ject.chat.application.dto;

import java.time.Instant;

/**
 * CH-1 채팅 목록 행의 마지막 메시지
 *
 * @param messageId 마지막 메시지 ID
 * @param preview   타입별 한 줄 미리보기 문구
 * @param sentAt    보낸 시각
 */
public record ChatRoomLastMessage(Long messageId, String preview, Instant sentAt) {
}
