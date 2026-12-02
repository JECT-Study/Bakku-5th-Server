package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.port.ChatMemberPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 상대와 대화를 계속할 수 있는지 한 번 판정한다. CH-2 상세 조회와 CH-4 전송이 같은 결과를 재사용해 둘의 판정이 어긋나지 않게 한다.
 * {@link com.ject.chat.application.dto.ChatInputDisabledReason#OTHER_EXCHANGE_COMPLETED}는 이 판정에 포함하지 않는다
 * (대화 자체는 막지 않는 사유이기 때문)
 */
@Service
@RequiredArgsConstructor
public class ChatRoomMessageAccessPolicy {

    private final ChatMemberPort chatMemberPort;

    /**
     * 승인된 우선순위(BLOCKED → COUNTERPART_WITHDRAWN → COUNTERPART_RESTRICTED → MEMBER_RESTRICTED →
     * COUNTERPART_LEFT)로 사유를 하나만 돌려준다. 막을 사유가 없으면 null
     */
    public ChatInputDisabledReason evaluate(Long viewerId, Long counterpartId, boolean counterpartLeft) {
        if (chatMemberPort.isBlocked(viewerId, counterpartId)) {
            return ChatInputDisabledReason.BLOCKED;
        }
        if (chatMemberPort.getSummary(counterpartId).withdrawn()) {
            return ChatInputDisabledReason.COUNTERPART_WITHDRAWN;
        }
        if (chatMemberPort.getRestriction(counterpartId).restricted()) {
            return ChatInputDisabledReason.COUNTERPART_RESTRICTED;
        }
        if (chatMemberPort.getRestriction(viewerId).restricted()) {
            return ChatInputDisabledReason.MEMBER_RESTRICTED;
        }
        if (counterpartLeft) {
            return ChatInputDisabledReason.COUNTERPART_LEFT;
        }
        return null;
    }
}
