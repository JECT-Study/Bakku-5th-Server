package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.*;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.application.dto.*;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.image.ImageUrlResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@Tag("210-chat-room-state-realtime-sync")
class ChatRoomSnapshotEventPublisherTest {

    private static final Instant NOW = Instant.parse("2026-12-01T06:00:00Z");
    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private ChatRoomSnapshotEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ChatEventMetadataFactory metadataFactory = new ChatEventMetadataFactory(
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
        publisher = new ChatRoomSnapshotEventPublisher(messagingTemplate, metadataFactory,
                new ImageUrlResolver("https://cdn.example"));
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-1")
    @DisplayName("CH-1 전체 행을 회원 전역 ROOM_SUMMARY_UPDATED로 발행한다")
    void publishRoomSummaryUpdated_sendsFullSnapshotToRecipientOnly() {
        publisher.publishRoomSummaryUpdated(101L, 5L, summary());

        ChatUserEvent<?> event = captureEvent();
        assertEquals(ChatUserEventType.ROOM_SUMMARY_UPDATED, event.type());
        assertEquals(5L, event.chatRoomId());
        assertEquals(7, UUID.fromString(event.eventId()).version());
        ChatRoomSummaryResponse data = assertInstanceOf(ChatRoomSummaryResponse.class, event.data());
        assertEquals("https://cdn.example/api/v1/images/post/10.jpg", data.post().thumbnailUrl());
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-1")
    @DisplayName("최신 전체 안 읽은 수를 회원 전역 TOTAL_UNREAD_COUNT_UPDATED로 발행한다")
    void publishTotalUnreadCountUpdated_sendsLatestTotalToRecipientOnly() {
        publisher.publishTotalUnreadCountUpdated(101L, 5L, 7);

        ChatUserEvent<?> event = captureEvent();
        assertEquals(ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED, event.type());
        assertEquals(7, assertInstanceOf(ChatTotalUnreadCountData.class, event.data()).totalUnreadCount());
    }

    private ChatUserEvent<?> captureEvent() {
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-rooms"),
                eventCaptor.capture());
        return assertInstanceOf(ChatUserEvent.class, eventCaptor.getValue());
    }

    private static ChatRoomSummaryResult summary() {
        return new ChatRoomSummaryResult(5L, 1L,
                new ChatRoomCounterpartSummary(202L, "상대", false),
                new ChatRoomPostSummary(10L, "post/10.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(121L, "최근 메시지", NOW), 3, true);
    }
}
