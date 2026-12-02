package com.ject.chat.application.port;

/**
 * (senderUserId, clientMessageId) 조합을 다른 방의 요청이 먼저 저장해 DB 유일성 제약
 * (uq_chat_message_sender_client_message)에 걸렸다. 같은 방 요청은 행 잠금으로 직렬화되므로 이 경합은 항상
 * 다른 방에서 같은 발신자 UUID를 재사용한 요청이며, Handler는 재조회 없이 바로 CHAT_012로 확정한다.
 * infrastructure 전용 예외(DataIntegrityViolationException 등)를 상속하지 않는 application 경계의
 * 일반 예외다
 */
public class ChatMessageSaveConflictException extends RuntimeException {

    public ChatMessageSaveConflictException(Long senderUserId, String clientMessageId) {
        this(senderUserId, clientMessageId, null);
    }

    public ChatMessageSaveConflictException(Long senderUserId, String clientMessageId, Throwable cause) {
        super("이미 사용된 멱등 key입니다. senderUserId=" + senderUserId + ", clientMessageId=" + clientMessageId, cause);
    }
}
