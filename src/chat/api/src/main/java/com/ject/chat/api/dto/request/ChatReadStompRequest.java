package com.ject.chat.api.dto.request;

import com.ject.chat.api.dto.validation.UuidV7;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * STOMP {@code SEND /app/chat-rooms/{chatRoomId}/read} 요청 payload (#202). 회원 ID는 이 payload로
 * 받지 않고 CONNECT의 {@code ChatMemberPrincipal}만 쓴다
 */
public record ChatReadStompRequest(
        @NotBlank @UuidV7
        String requestId,

        @NotNull @Positive
        Long lastReadMessageId
) {

    public ReadChatMessagesCommand toCommand(Long chatRoomId, Long memberId) {
        return new ReadChatMessagesCommand(chatRoomId, memberId, lastReadMessageId);
    }
}
