package com.ject.chat.application.event;

import java.util.Objects;

/**
 * 일반 사용자 메시지(TEXT·IMAGE·PLACE)가 신규로 저장되고 방 상태까지 갱신됐을 때 발행한다. 같은
 * {@code clientMessageId} 멱등 재요청의 기존 메시지 반환 경로에서는 발행하지 않는다. chat api listener가 커밋
 * 뒤 이 변경을 #198 사용자 전역 {@code ROOM_SUMMARY_UPDATED}·{@code TOTAL_UNREAD_COUNT_UPDATED}로
 * 매핑해 발행한다 (#210). chat 메시지 트랜잭션 안에서 발행한다
 */
public record ChatUserMessageCreated(Long messageId, Long senderMemberId) {

    public ChatUserMessageCreated {
        Objects.requireNonNull(messageId);
        Objects.requireNonNull(senderMemberId);
    }
}
