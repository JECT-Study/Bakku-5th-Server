package com.ject.chat.application.event;

import java.util.Objects;

/**
 * chat 메시지 트랜잭션에서 실제 DB 변경이 일어났을 때 발행한다. chat api listener가 커밋 뒤 이 변경을 #198
 * MESSAGE_CREATED·MESSAGE_UPDATED로 매핑해 발행한다 (#204). chat 메시지 트랜잭션 안에서 발행한다.
 */
public record ChatMessageChanged(Long messageId, ChatMessageChangeType changeType) {

    public ChatMessageChanged {
        Objects.requireNonNull(messageId);
        Objects.requireNonNull(changeType);
    }
}
