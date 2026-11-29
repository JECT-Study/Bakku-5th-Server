package com.ject.chat.application.dto;

import java.util.List;

/**
 * CH-1 전체 채팅 목록 결과 한 페이지
 *
 * @param totalUnreadCount 현재 페이지·필터와 무관한, 노출 가능한 전체 방의 안 읽은 수 합계 (채팅 탭 배지)
 */
public record ChatRoomListPage(
        List<ChatRoomSummaryResult> content,
        ChatRoomCursor nextCursor,
        boolean hasNext,
        int totalUnreadCount
) {
}
