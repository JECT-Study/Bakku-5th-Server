package com.ject.chat.api.dto.event;

/**
 * {@code COUNTERPART_STATUS_CHANGED} 이벤트 data (#198, #210)
 *
 * @param counterpartUserId 상대 회원 ID
 * @param status             상대의 바뀐 상태
 */
public record ChatCounterpartStatusData(
        Long counterpartUserId,
        ChatCounterpartStatus status
) {
}
