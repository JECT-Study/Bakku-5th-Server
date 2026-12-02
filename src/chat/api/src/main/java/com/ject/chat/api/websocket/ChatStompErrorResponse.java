package com.ject.chat.api.websocket;

/**
 * STOMP ERROR frame body의 최소 계약. REST {@code ApiResponse}를 가장하지 않는다 (#187)
 */
public record ChatStompErrorResponse(String code, String message) {
}
