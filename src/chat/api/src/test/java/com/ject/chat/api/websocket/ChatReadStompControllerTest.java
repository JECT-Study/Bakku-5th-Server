package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.*;
import com.ject.chat.api.dto.request.ChatReadStompRequest;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.application.dto.*;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import com.ject.chat.application.dto.query.GetChatReadDeliveryQuery;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Tag("202-chat-read-realtime-sync")
class ChatReadStompControllerTest {

    private static final String REQUEST_ID = "01933f5e-7b2a-7000-8000-000000000001";
    private static final Instant NOW = Instant.parse("2026-11-30T05:31:00Z");

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private ChatReadStompController controller;

    @BeforeEach
    void setUp() {
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        ChatEventMetadataFactory metadataFactory = new ChatEventMetadataFactory(serviceTime);
        controller = new ChatReadStompController(commandBus, queryBus, messagingTemplate, metadataFactory,
                new ChatCommandErrorResponseFactory(metadataFactory, JsonMapper.builder().build()),
                new ImageUrlResolver("https://cdn.example"));
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-2")
    @Tag("AC:202-chat-read-realtime-sync:AC-3")
    @Tag("AC:202-chat-read-realtime-sync:AC-4")
    @Tag("AC:202-chat-read-realtime-sync:AC-5")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-4")
    @DisplayName("실제 읽음 위치 전진은 양 참여자 방 이벤트와 읽은 회원 전역 이벤트 2종을 발행한다")
    void readMessages_advanced_publishesRoomAndReaderGlobalEvents() {
        when(commandBus.send(any())).thenReturn(new ReadMessagesResult(5L, 121L, 0, true));
        when(queryBus.send(any())).thenReturn(delivery());

        controller.readMessages(5L, new ChatReadStompRequest(REQUEST_ID, 121L),
                new ChatMemberPrincipal(101L));

        ArgumentCaptor<ReadChatMessagesCommand> commandCaptor = ArgumentCaptor.forClass(ReadChatMessagesCommand.class);
        verify(commandBus).send(commandCaptor.capture());
        assertEquals(new ReadChatMessagesCommand(5L, 101L, 121L), commandCaptor.getValue());
        verify(queryBus).send(new GetChatReadDeliveryQuery(5L, 101L));

        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> destinationCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate, times(4)).convertAndSendToUser(
                userCaptor.capture(), destinationCaptor.capture(), eventCaptor.capture());

        List<Integer> roomEventIndexes = java.util.stream.IntStream.range(0, eventCaptor.getAllValues().size())
                .filter(index -> eventCaptor.getAllValues().get(index) instanceof ChatRoomEvent<?>)
                .boxed().toList();
        assertEquals(2, roomEventIndexes.size());
        assertEquals(Set.of("101", "202"), roomEventIndexes.stream()
                .map(index -> userCaptor.getAllValues().get(index)).collect(java.util.stream.Collectors.toSet()));
        for (int index : roomEventIndexes) {
            assertEquals("/queue/chat-rooms/5", destinationCaptor.getAllValues().get(index));
            Object rawEvent = eventCaptor.getAllValues().get(index);
            ChatRoomEvent<?> event = assertInstanceOf(ChatRoomEvent.class, rawEvent);
            assertEquals(ChatRoomEventType.READ_POSITION_UPDATED, event.type());
            assertEquals(7, UUID.fromString(event.eventId()).version());
            ChatReadPositionData data = assertInstanceOf(ChatReadPositionData.class, event.data());
            assertEquals(101L, data.readerUserId());
            assertEquals(121L, data.lastReadMessageId());
        }

        List<Integer> userEventIndexes = java.util.stream.IntStream.range(0, eventCaptor.getAllValues().size())
                .filter(index -> eventCaptor.getAllValues().get(index) instanceof ChatUserEvent<?>)
                .boxed().toList();
        assertEquals(2, userEventIndexes.size());
        userEventIndexes.forEach(index -> {
            assertEquals("101", userCaptor.getAllValues().get(index));
            assertEquals("/queue/chat-rooms", destinationCaptor.getAllValues().get(index));
        });
        ChatUserEvent<?> summaryEvent = userEventIndexes.stream()
                .map(index -> (ChatUserEvent<?>) eventCaptor.getAllValues().get(index))
                .filter(event -> event.type() == ChatUserEventType.ROOM_SUMMARY_UPDATED)
                .findFirst().orElseThrow();
        assertEquals(ChatUserEventType.ROOM_SUMMARY_UPDATED, summaryEvent.type());
        ChatRoomSummaryResponse summary = assertInstanceOf(ChatRoomSummaryResponse.class, summaryEvent.data());
        assertEquals("https://cdn.example/api/v1/images/post/10.jpg", summary.post().thumbnailUrl());

        ChatUserEvent<?> totalEvent = userEventIndexes.stream()
                .map(index -> (ChatUserEvent<?>) eventCaptor.getAllValues().get(index))
                .filter(event -> event.type() == ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED)
                .findFirst().orElseThrow();
        assertEquals(ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED, totalEvent.type());
        assertEquals(7, assertInstanceOf(ChatTotalUnreadCountData.class, totalEvent.data()).totalUnreadCount());
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-6")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-4")
    @DisplayName("동일하거나 stale인 읽음 요청은 전달 조회와 이벤트 발행을 생략한다")
    void readMessages_notAdvanced_doesNotQueryOrPublish() {
        when(commandBus.send(any())).thenReturn(new ReadMessagesResult(5L, 130L, 0, false));

        controller.readMessages(5L, new ChatReadStompRequest(REQUEST_ID, 121L),
                new ChatMemberPrincipal(101L));

        verify(commandBus).send(any(ReadChatMessagesCommand.class));
        verifyNoInteractions(queryBus, messagingTemplate);
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-1")
    @DisplayName("읽음 destination의 방 ID는 양수여야 한다")
    void readMessages_nonPositiveChatRoomId_rejectsBeforeCommand() {
        for (Long chatRoomId : List.of(0L, -1L)) {
            assertThrows(ChatStompException.class, () -> controller.readMessages(chatRoomId,
                    new ChatReadStompRequest(REQUEST_ID, 121L), new ChatMemberPrincipal(101L)));
        }
        verifyNoInteractions(commandBus, queryBus, messagingTemplate);
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-1")
    @DisplayName("Principal이 없으면 기존 토큰 누락 오류로 명령 전에 거부한다")
    void readMessages_missingPrincipal_rejectsBeforeCommand() {
        assertThrows(ChatStompException.class, () -> controller.readMessages(5L,
                new ChatReadStompRequest(REQUEST_ID, 121L), null));

        verifyNoInteractions(commandBus, queryBus, messagingTemplate);
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-7")
    @DisplayName("읽음 명령 실패는 requestId와 destination을 보존한 개인 오류로 보낸다")
    void handleReadError_domainFailure_sendsPersonalError() throws Exception {
        Method handler = ChatReadStompController.class.getMethod(
                "handleReadError", Message.class, java.security.Principal.class, Exception.class);
        handler.invoke(controller, message(), new ChatMemberPrincipal(101L),
                new com.ject.chat.domain.exception.ChatException(
                        com.ject.chat.domain.exception.ChatErrorCode.MESSAGE_NOT_IN_ROOM));

        ArgumentCaptor<Object> responseCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-errors"),
                responseCaptor.capture());
        ChatCommandErrorResponse response = assertInstanceOf(ChatCommandErrorResponse.class,
                responseCaptor.getValue());
        assertEquals(REQUEST_ID, response.requestId());
        assertEquals("/app/chat-rooms/5/read", response.destination());
        assertEquals("CHAT_007", response.code());
    }

    private static ChatReadDeliveryResult delivery() {
        ChatRoomSummaryResult summary = new ChatRoomSummaryResult(5L, 1L,
                new ChatRoomCounterpartSummary(202L, "상대", false),
                new ChatRoomPostSummary(10L, "post/10.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(121L, "최근 메시지", NOW), 0, true);
        return new ChatReadDeliveryResult(List.of(101L, 202L), summary, 7);
    }

    private static Message<byte[]> message() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat-rooms/5/read");
        accessor.setLeaveMutable(true);
        String payload = "{\"requestId\":\"" + REQUEST_ID + "\"}";
        return MessageBuilder.createMessage(payload.getBytes(StandardCharsets.UTF_8), accessor.getMessageHeaders());
    }
}
