package com.ject.chat.api.websocket;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * SEND 명령 실패를 개인 오류 destination({@code /user/queue/chat-errors})으로 보내는 계약 (#198)
 *
 * @param requestId  입력 JSON에서 읽은 유효한 UUID v7, 읽을 수 없으면 서버가 만든 UUID v7
 * @param occurredAt Asia/Seoul offset 시각
 */
public record ChatCommandErrorResponse(
        String requestId,
        String destination,
        String code,
        int status,
        String message,
        boolean retryable,
        OffsetDateTime occurredAt,
        List<ChatCommandFieldError> errors
) {
}
