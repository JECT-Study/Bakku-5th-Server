package com.ject.chat.api.dto.request;

import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.validation.UuidV7;
import com.ject.chat.api.dto.validation.ValidStompSendMessage;
import com.ject.chat.application.dto.ChatMessageSendType;
import com.ject.chat.application.dto.ChatPlace;
import com.ject.chat.application.dto.command.SendChatMessageCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * STOMP {@code SEND /app/chat-rooms/{chatRoomId}/messages} 요청 payload (#198, #200)
 */
@ValidStompSendMessage
public record ChatMessageStompRequest(
        @NotBlank @UuidV7
        String requestId,

        @NotBlank @UuidV7
        String clientMessageId,

        @NotNull
        MessageType type,

        String text,

        List<String> imageKeys,

        @Valid
        PlaceRequest place
) {

    public SendChatMessageCommand toCommand(Long chatRoomId, Long senderUserId) {
        return new SendChatMessageCommand(
                chatRoomId,
                senderUserId,
                clientMessageId,
                ChatMessageSendType.valueOf(type.name()),
                text,
                imageKeys,
                toPlace());
    }

    private ChatPlace toPlace() {
        return place == null ? null : new ChatPlace(place.name(), place.address(), place.lat(), place.lng());
    }
}
