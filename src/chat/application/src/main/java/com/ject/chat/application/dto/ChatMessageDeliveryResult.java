package com.ject.chat.application.dto;

import java.util.List;

/**
 * SEND 성공 뒤 이벤트 발행에 필요한 최소 스냅샷
 *
 * @param recipientMemberIds 명령 처리 시점에 방에 남아 있는(leftAt is null) 참여자 ID
 */
public record ChatMessageDeliveryResult(
        ChatMessageResult message,
        List<Long> recipientMemberIds
) {
}
