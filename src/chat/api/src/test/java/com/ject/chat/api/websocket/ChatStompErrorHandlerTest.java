package com.ject.chat.api.websocket;

import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatStompErrorHandlerTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ChatStompErrorHandler handler = new ChatStompErrorHandler(jsonMapper);

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("중첩 DomainException의 code·status·message를 ERROR header와 JSON body에 보존한다")
    void handle_domainException_preservesErrorContract() throws Exception {
        Message<byte[]> clientMessage = message(StompCommand.SUBSCRIBE);
        Throwable failure = new MessageDeliveryException(clientMessage,
                "delivery failed", new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT));

        Message<byte[]> result = handler.handleClientMessageProcessingError(clientMessage, failure);
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        JsonNode body = jsonMapper.readTree(result.getPayload());

        assertEquals(StompCommand.ERROR, accessor.getCommand());
        assertEquals("CHAT_002", accessor.getFirstNativeHeader("code"));
        assertEquals("403", accessor.getFirstNativeHeader("status"));
        assertEquals("채팅방 참여자가 아닙니다.", accessor.getMessage());
        assertEquals("application/json", accessor.getFirstNativeHeader("content-type"));
        assertEquals("CHAT_002", body.get("code").asString());
        assertEquals("채팅방 참여자가 아닙니다.", body.get("message").asString());
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("예상하지 못한 오류는 INTERNAL_001이고 원래 예외와 토큰을 노출하지 않는다")
    void handle_unexpectedException_returnsInternalWithoutSensitiveText() {
        Message<byte[]> clientMessage = message(StompCommand.CONNECT);
        String sensitiveToken = "eyJ-secret-access-token";

        Message<byte[]> result = handler.handleClientMessageProcessingError(clientMessage,
                new IllegalStateException("failed token=" + sensitiveToken));
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        String exposed = accessor.toNativeHeaderMap() + new String(result.getPayload(), StandardCharsets.UTF_8);

        assertEquals("INTERNAL_001", accessor.getFirstNativeHeader("code"));
        assertEquals("500", accessor.getFirstNativeHeader("status"));
        assertFalse(exposed.contains(sensitiveToken));
        assertFalse(exposed.contains("IllegalStateException"));
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("DomainException의 사용자 지정 메시지 대신 승인 ErrorCode 메시지를 노출한다")
    void handle_domainExceptionWithSensitiveMessage_usesApprovedErrorCodeMessage() throws Exception {
        String sensitiveText = "Authorization=Bearer secret-token";
        Message<byte[]> clientMessage = message(StompCommand.SUBSCRIBE);

        Message<byte[]> result = handler.handleClientMessageProcessingError(clientMessage,
                new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT, sensitiveText));
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        JsonNode body = jsonMapper.readTree(result.getPayload());

        assertEquals("채팅방 참여자가 아닙니다.", accessor.getMessage());
        assertEquals("채팅방 참여자가 아닙니다.", body.get("message").asString());
        assertFalse(new String(result.getPayload(), StandardCharsets.UTF_8).contains(sensitiveText));
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("ERROR body 직렬화 실패도 header와 body가 일치하는 INTERNAL_001로 안전하게 변환한다")
    void handle_serializationFailure_returnsConsistentInternalError() throws Exception {
        JsonMapper failingMapper = mock(JsonMapper.class);
        when(failingMapper.writeValueAsBytes(any()))
                .thenThrow(new JacksonException("secret-token") { });
        ChatStompErrorHandler failingHandler = new ChatStompErrorHandler(failingMapper);

        Message<byte[]> result = failingHandler.handleClientMessageProcessingError(
                message(StompCommand.SUBSCRIBE), new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT));
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        JsonNode body = jsonMapper.readTree(result.getPayload());

        assertEquals("INTERNAL_001", accessor.getFirstNativeHeader("code"));
        assertEquals("500", accessor.getFirstNativeHeader("status"));
        assertEquals("INTERNAL_001", body.get("code").asString());
        assertEquals("서버 내부 오류가 발생했습니다.", body.get("message").asString());
        assertFalse(new String(result.getPayload(), StandardCharsets.UTF_8).contains("secret-token"));
    }

    private static Message<byte[]> message(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("session-1");
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
