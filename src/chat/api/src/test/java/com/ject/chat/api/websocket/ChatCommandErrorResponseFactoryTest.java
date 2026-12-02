package com.ject.chat.api.websocket;

import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.common.core.time.ServiceTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ChatCommandErrorResponseFactoryTest {

    private ChatCommandErrorResponseFactory factory;

    @BeforeEach
    void setUp() {
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(
                Instant.parse("2026-11-30T05:31:00Z"), ZoneId.of("Asia/Seoul")));
        factory = new ChatCommandErrorResponseFactory(
                new ChatEventMetadataFactory(serviceTime), JsonMapper.builder().build());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-9")
    @DisplayName("메시징 예외가 감싼 도메인 오류도 원래 CHAT 코드를 보존한다")
    void from_wrappedDomainException_preservesDomainError() {
        Message<byte[]> message = message("{\"requestId\":\"01933f5e-7b2a-7000-8000-000000000001\"}");
        MessageDeliveryException exception = new MessageDeliveryException(
                message, "delivery failed", new ChatException(ChatErrorCode.COUNTERPART_LEFT));

        ChatCommandErrorResponse response = factory.from(message, exception);

        assertEquals("CHAT_004", response.code());
        assertEquals(409, response.status());
        assertFalse(response.retryable());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-9")
    @DisplayName("읽을 수 없는 payload는 COMMON_002이며 서버가 UUID v7 requestId를 만든다")
    void from_unreadablePayload_generatesRequestId() {
        Message<byte[]> message = message("{broken");

        ChatCommandErrorResponse response = factory.from(message, new MessageConversionException("invalid json"));

        assertEquals("COMMON_002", response.code());
        assertEquals(7, UUID.fromString(response.requestId()).version());
        assertEquals("/app/chat-rooms/5/messages", response.destination());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-9")
    @DisplayName("메시징 예외가 감싼 역직렬화 오류도 COMMON_002로 분류한다")
    void from_wrappedMessageConversionException_preservesUnreadableBodyError() {
        Message<byte[]> message = message("{broken");
        MessageDeliveryException exception = new MessageDeliveryException(
                message, "delivery failed", new MessageConversionException("invalid json"));

        ChatCommandErrorResponse response = factory.from(message, exception);

        assertEquals("COMMON_002", response.code());
        assertFalse(response.retryable());
    }

    private static Message<byte[]> message(String payload) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat-rooms/5/messages");
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(payload.getBytes(StandardCharsets.UTF_8), accessor.getMessageHeaders());
    }
}
