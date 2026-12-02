package com.ject.chat.api.dto.event;

/**
 * {@code TOTAL_UNREAD_COUNT_UPDATED} 이벤트 data (#202)
 *
 * @param totalUnreadCount 읽은 회원 기준 차단·퇴장 방을 제외한 전체 안 읽은 수
 */
public record ChatTotalUnreadCountData(
        int totalUnreadCount
) {
}
