package com.ject.chat.api.dto.event;

/**
 * {@code COUNTERPART_STATUS_CHANGED} 이벤트의 상대 상태 (#198). #210은 명시적 CH-7 나가기 뒤
 * {@code LEFT}만 발행하고, 나머지는 #198 계약에만 존재한다
 */
public enum ChatCounterpartStatus {
    ACTIVE,
    LEFT,
    WITHDRAWN,
    RESTRICTED,
    BLOCKED
}
