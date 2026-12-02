package com.ject.chat.application.dto;

import java.util.List;

/**
 * 읽음 위치가 실제로 전진했을 때 이벤트 발행에 필요한 최소 스냅샷 (#202)
 *
 * @param recipientMemberIds 조회 시점에 방에 남아 있는(leftAt is null) 현재 참여자 ID
 * @param roomSummary        읽은 회원 기준 CH-1 목록 행 전체 스냅샷
 * @param totalUnreadCount   읽은 회원 기준 차단·퇴장 방을 제외한 전체 안 읽은 수
 */
public record ChatReadDeliveryResult(
        List<Long> recipientMemberIds,
        ChatRoomSummaryResult roomSummary,
        int totalUnreadCount
) {
}
