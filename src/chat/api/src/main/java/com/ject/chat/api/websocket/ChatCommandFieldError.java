package com.ject.chat.api.websocket;

/**
 * SEND 명령 검증 실패의 필드별 오류 (#198)
 */
public record ChatCommandFieldError(String field, String message) {
}
