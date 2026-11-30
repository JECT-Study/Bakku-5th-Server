package com.ject.chat.api.websocket;

import com.ject.common.core.exception.DomainException;
import com.ject.common.core.exception.ErrorCode;

/**
 * STOMP CONNECT·SUBSCRIBE 보안 판정에서 기존 오류 코드를 보존해 던지는 protocol 예외 (#187)
 */
public class ChatStompException extends DomainException {

    public ChatStompException(ErrorCode errorCode) {
        super(errorCode);
    }
}
