package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.enums.CardType;
import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.response.CardMessageContent;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.application.dto.CardMessageContentResult;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.ChatRoomRealtimeDeliveryResult;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
import com.ject.chat.application.dto.query.GetChatRoomRealtimeDeliveryQuery;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.image.ImageUrlResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@Tag("204-chat-card-system-message-realtime-publish")
class ChatServerMessageEventListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");

    private final QueryBus queryBus = mock(QueryBus.class);
    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private final ChatRoomSnapshotEventPublisher snapshotPublisher = mock(ChatRoomSnapshotEventPublisher.class);
    private final ChatRoomSummaryResult roomSummary = mock(ChatRoomSummaryResult.class);
    private ChatServerMessageEventListener listener;

    @BeforeEach
    void setUp() {
        ChatEventMetadataFactory metadataFactory = new ChatEventMetadataFactory(
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
        listener = new ChatServerMessageEventListener(queryBus, messagingTemplate, metadataFactory,
                new ImageUrlResolver("https://cdn.example"), snapshotPublisher);
        when(queryBus.send(any())).thenAnswer(invocation -> {
            Object query = invocation.getArgument(0);
            if (query instanceof GetServerChatMessageDeliveryQuery) return delivery();
            if (query instanceof GetChatRoomRealtimeDeliveryQuery) return realtime();
            throw new AssertionError("예상하지 못한 query: " + query);
        });
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-6")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-2")
    @DisplayName("생성된 서버 메시지는 현재 참여자에게 MESSAGE_CREATED로 발행한다")
    void handle_created_publishesMessageCreated() {
        listener.handle(new ChatMessageChanged(501L, ChatMessageChangeType.CREATED));

        assertPublished(ChatRoomEventType.MESSAGE_CREATED);
        verify(snapshotPublisher).publishRoomSummaryUpdated(101L, 5L, roomSummary);
        verify(snapshotPublisher).publishRoomSummaryUpdated(202L, 5L, roomSummary);
        verify(snapshotPublisher).publishTotalUnreadCountUpdated(101L, 5L, 7);
        verify(snapshotPublisher).publishTotalUnreadCountUpdated(202L, 5L, 7);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-3")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-3")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-8")
    @DisplayName("갱신된 카드는 현재 참여자에게 MESSAGE_UPDATED로 발행한다")
    void handle_updated_publishesMessageUpdated() {
        listener.handle(new ChatMessageChanged(501L, ChatMessageChangeType.UPDATED));

        assertPublished(ChatRoomEventType.MESSAGE_UPDATED);
        verify(snapshotPublisher).publishRoomSummaryUpdated(101L, 5L, roomSummary);
        verify(snapshotPublisher).publishRoomSummaryUpdated(202L, 5L, roomSummary);
        verify(snapshotPublisher, never()).publishTotalUnreadCountUpdated(anyLong(), anyLong(), anyInt());
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-5")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-6")
    @DisplayName("서버 메시지 변경은 chat 저장 트랜잭션 커밋 뒤에만 STOMP로 전달한다")
    void handle_runsAfterCommitWithoutFallback() throws NoSuchMethodException {
        Method method = ChatServerMessageEventListener.class.getDeclaredMethod("handle", ChatMessageChanged.class);
        TransactionalEventListener annotation = method.getAnnotation(TransactionalEventListener.class);

        assertEquals(TransactionPhase.AFTER_COMMIT, annotation.phase());
        assertFalse(annotation.fallbackExecution());
    }

    private void assertPublished(ChatRoomEventType expectedType) {
        verify(queryBus).send(new GetServerChatMessageDeliveryQuery(501L));
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-rooms/5"),
                eventCaptor.capture());
        verify(messagingTemplate).convertAndSendToUser(eq("202"), eq("/queue/chat-rooms/5"),
                eventCaptor.capture());

        for (Object rawEvent : eventCaptor.getAllValues()) {
            ChatRoomEvent<?> event = assertInstanceOf(ChatRoomEvent.class, rawEvent);
            assertEquals(expectedType, event.type());
            assertEquals(5L, event.chatRoomId());
            assertEquals(7, UUID.fromString(event.eventId()).version());
            assertEquals("+09:00", event.occurredAt().getOffset().toString());
            MessageResponse message = assertInstanceOf(MessageResponse.class, event.data());
            assertEquals(MessageType.CARD, message.type());
            assertEquals(null, message.senderUserId());
            CardMessageContent content = assertInstanceOf(CardMessageContent.class, message.content());
            assertEquals(CardType.APPOINTMENT_PROPOSAL, content.cardType());
            assertEquals(31L, content.targetId());
        }
    }

    private static ChatMessageDeliveryResult delivery() {
        ChatMessageResult message = new ChatMessageResult(
                501L,
                5L,
                null,
                com.ject.chat.application.dto.ChatMessageType.CARD,
                new CardMessageContentResult(
                        com.ject.chat.application.dto.ChatMessageCardType.APPOINTMENT_PROPOSAL, 31L),
                null,
                NOW);
        return new ChatMessageDeliveryResult(message, List.of(101L, 202L));
    }

    private ChatRoomRealtimeDeliveryResult realtime() {
        return new ChatRoomRealtimeDeliveryResult(roomSummary, 7);
    }
}
