package com.ject.chat.application.dto;

/**
 * CH-1 채팅 목록 행 하나
 *
 * @param chatRoomId          채팅방 ID
 * @param exchangeId          연결된 교환 ID
 * @param counterpart         상대 요약
 * @param post                게시글 요약
 * @param badge               방 배지. 게시글 상태가 RESERVED·COMPLETED가 아니면 null
 * @param lastMessage         마지막 메시지
 * @param unreadCount         조회 회원 기준 이 방의 안 읽은 수
 * @param notificationEnabled 조회 회원의 이 방 알림 설정
 */
public record ChatRoomSummaryResult(
        Long chatRoomId,
        Long exchangeId,
        ChatRoomCounterpartSummary counterpart,
        ChatRoomPostSummary post,
        ChatRoomListStatus badge,
        ChatRoomLastMessage lastMessage,
        int unreadCount,
        boolean notificationEnabled
) {
}
