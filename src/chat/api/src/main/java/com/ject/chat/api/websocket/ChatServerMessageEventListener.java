package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * chat 메시지 트랜잭션 커밋 뒤({@code AFTER_COMMIT}) {@link ChatMessageChanged}를 받아 #198
 * {@code MESSAGE_CREATED}·{@code MESSAGE_UPDATED}로 현재 참여자에게 개인 destination으로 발행한다
 * (#204, AC-6)
 */
@Component
@RequiredArgsConstructor
public class ChatServerMessageEventListener {

    private final QueryBus queryBus;
    private final SimpMessagingTemplate messagingTemplate;
    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final ImageUrlResolver imageUrlResolver;

    @TransactionalEventListener
    public void handle(ChatMessageChanged event) {
        ChatMessageDeliveryResult delivery = queryBus.send(new GetServerChatMessageDeliveryQuery(event.messageId()));
        ChatRoomEventType type = toEventType(event.changeType());
        MessageResponse data = MessageResponse.from(delivery.message(), imageUrlResolver);
        ChatRoomEvent<MessageResponse> chatRoomEvent = new ChatRoomEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                type,
                chatEventMetadataFactory.occurredAt(),
                delivery.message().chatRoomId(),
                data);
        String destination = "/queue/chat-rooms/" + delivery.message().chatRoomId();
        for (Long recipientMemberId : delivery.recipientMemberIds()) {
            messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), destination, chatRoomEvent);
        }
    }

    private static ChatRoomEventType toEventType(ChatMessageChangeType changeType) {
        return switch (changeType) {
            case CREATED -> ChatRoomEventType.MESSAGE_CREATED;
            case UPDATED -> ChatRoomEventType.MESSAGE_UPDATED;
        };
    }
}
