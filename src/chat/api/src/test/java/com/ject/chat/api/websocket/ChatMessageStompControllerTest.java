package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.request.ChatMessageStompRequest;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.TextMessageContentResult;
import com.ject.chat.application.dto.command.SendChatMessageCommand;
import com.ject.chat.application.dto.query.GetChatMessageDeliveryQuery;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.image.ImageUrlResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChatMessageStompControllerTest {

    private static final String REQUEST_ID = "01933f5e-7b2a-7000-8000-000000000001";
    private static final String CLIENT_MESSAGE_ID = "01933f5e-7b2a-7000-8000-000000000002";
    private static final Instant NOW = Instant.parse("2026-11-30T05:31:00Z");

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private ChatMessageStompController controller;

    @BeforeEach
    void setUp() {
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        ChatEventMetadataFactory metadataFactory = new ChatEventMetadataFactory(serviceTime);
        controller = new ChatMessageStompController(
                commandBus,
                queryBus,
                messagingTemplate,
                metadataFactory,
                new ChatCommandErrorResponseFactory(metadataFactory, JsonMapper.builder().build()),
                new ImageUrlResolver("https://cdn.example"));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-1")
    @Tag("AC:200-chat-message-send:AC-6")
    @Tag("AC:200-chat-message-send:AC-10")
    @DisplayName("SEND는 Principal 회원으로 명령을 실행하고 현재 참여자 모두에게 MESSAGE_CREATED를 보낸다")
    void sendMessage_authenticatedPrincipal_publishesMessageCreatedToAllRecipients() {
        when(commandBus.send(any())).thenReturn(501L);
        when(queryBus.send(any())).thenReturn(delivery());

        controller.sendMessage(5L, textRequest(), new ChatMemberPrincipal(101L));

        ArgumentCaptor<SendChatMessageCommand> commandCaptor = ArgumentCaptor.forClass(SendChatMessageCommand.class);
        verify(commandBus).send(commandCaptor.capture());
        assertEquals(101L, commandCaptor.getValue().senderUserId());
        assertEquals(5L, commandCaptor.getValue().chatRoomId());

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-rooms/5"), eventCaptor.capture());
        verify(messagingTemplate).convertAndSendToUser(eq("202"), eq("/queue/chat-rooms/5"), eventCaptor.capture());

        for (Object rawEvent : eventCaptor.getAllValues()) {
            ChatRoomEvent<?> event = assertInstanceOf(ChatRoomEvent.class, rawEvent);
            assertEquals(ChatRoomEventType.MESSAGE_CREATED, event.type());
            assertEquals(5L, event.chatRoomId());
            assertEquals(7, UUID.fromString(event.eventId()).version());
            assertEquals("+09:00", event.occurredAt().getOffset().toString());
            MessageResponse data = assertInstanceOf(MessageResponse.class, event.data());
            assertEquals(501L, data.messageId());
            assertEquals(CLIENT_MESSAGE_ID, data.clientMessageId());
        }
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-8")
    @DisplayName("같은 clientMessageId 재전송 결과도 저장 결과를 조회해 이벤트를 다시 발행한다")
    void sendMessage_idempotentResult_republishesEvent() {
        when(commandBus.send(any())).thenReturn(501L);
        when(queryBus.send(any())).thenReturn(delivery());

        controller.sendMessage(5L, textRequest(), new ChatMemberPrincipal(101L));
        controller.sendMessage(5L, textRequest(), new ChatMemberPrincipal(101L));

        verify(commandBus, times(2)).send(any());
        verify(queryBus, times(2)).send(any(GetChatMessageDeliveryQuery.class));
        verify(messagingTemplate, times(2))
                .convertAndSendToUser(eq("101"), eq("/queue/chat-rooms/5"), any(ChatRoomEvent.class));
        verify(messagingTemplate, times(2))
                .convertAndSendToUser(eq("202"), eq("/queue/chat-rooms/5"), any(ChatRoomEvent.class));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-9")
    @Tag("AC:200-chat-message-send:AC-10")
    @DisplayName("명령 실패는 requestId를 보존한 개인 오류로 보내고 재시도 가능 여부를 명시한다")
    void handleSendError_domainFailure_sendsPersonalError() {
        controller.handleSendError(message(), new ChatMemberPrincipal(101L),
                new ChatException(ChatErrorCode.COUNTERPART_LEFT));

        ArgumentCaptor<Object> responseCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-errors"), responseCaptor.capture());
        ChatCommandErrorResponse response = assertInstanceOf(ChatCommandErrorResponse.class, responseCaptor.getValue());
        assertEquals(REQUEST_ID, response.requestId());
        assertEquals("/app/chat-rooms/5/messages", response.destination());
        assertEquals("CHAT_004", response.code());
        assertEquals(409, response.status());
        assertFalse(response.retryable());
        assertTrue(response.errors().isEmpty());
        assertEquals("+09:00", response.occurredAt().getOffset().toString());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("SEND destination의 채팅방 ID는 양수여야 한다")
    void sendMessage_nonPositiveChatRoomId_rejectsBeforeCommand() {
        for (Long chatRoomId : List.of(0L, -1L)) {
            ChatStompException exception = assertThrows(ChatStompException.class,
                    () -> controller.sendMessage(chatRoomId, textRequest(), new ChatMemberPrincipal(101L)));

            assertEquals(com.ject.common.core.exception.CommonErrorCode.INVALID_INPUT, exception.getErrorCode());
        }
        verifyNoInteractions(commandBus, queryBus, messagingTemplate);
    }

    private static ChatMessageStompRequest textRequest() {
        return new ChatMessageStompRequest(REQUEST_ID, CLIENT_MESSAGE_ID, MessageType.TEXT,
                "내일 3시 어떠세요?", null, null);
    }

    private static ChatMessageDeliveryResult delivery() {
        ChatMessageResult result = new ChatMessageResult(
                501L,
                5L,
                101L,
                com.ject.chat.application.dto.ChatMessageType.TEXT,
                new TextMessageContentResult("내일 3시 어떠세요?", false),
                CLIENT_MESSAGE_ID,
                NOW);
        return new ChatMessageDeliveryResult(result, List.of(101L, 202L));
    }

    private static Message<byte[]> message() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat-rooms/5/messages");
        accessor.setLeaveMutable(true);
        String payload = "{\"requestId\":\"" + REQUEST_ID + "\"}";
        return MessageBuilder.createMessage(payload.getBytes(StandardCharsets.UTF_8), accessor.getMessageHeaders());
    }
}
