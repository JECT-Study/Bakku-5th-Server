package com.ject.chat.application.dto;

/**
 * 회원 한 명 기준 실시간 이벤트 발행에 필요한 최소 스냅샷 (#210)
 *
 * @param roomSummary      해당 회원 기준 CH-1 목록 행 전체 스냅샷
 * @param totalUnreadCount 해당 회원 기준 차단·퇴장 방을 제외한 전체 안 읽은 수
 */
public record ChatRoomRealtimeDeliveryResult(
        ChatRoomSummaryResult roomSummary,
        int totalUnreadCount
) {
}
