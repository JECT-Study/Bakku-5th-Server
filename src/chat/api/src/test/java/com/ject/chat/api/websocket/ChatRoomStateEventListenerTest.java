package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.*;
import com.ject.chat.application.dto.*;
import com.ject.chat.application.dto.query.*;
import com.ject.chat.application.event.ChatRoomNotificationChanged;
import com.ject.chat.application.event.ChatRoomParticipantLeft;
import com.ject.chat.application.event.ChatRoomStateChangeReason;
import com.ject.chat.application.event.ChatRoomStateChanged;
import com.ject.chat.application.event.ChatUserMessageCreated;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.core.time.ServiceTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("210-chat-room-state-realtime-sync")
class ChatRoomStateEventListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T06:00:00Z");
    private final QueryBus queryBus = mock(QueryBus.class);
    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private final ChatRoomSnapshotEventPublisher snapshotPublisher = mock(ChatRoomSnapshotEventPublisher.class);
    private ChatRoomStateEventListener listener;

    @BeforeEach
    void setUp() {
        ChatEventMetadataFactory metadataFactory = new ChatEventMetadataFactory(
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
        listener = new ChatRoomStateEventListener(queryBus, messagingTemplate, metadataFactory, snapshotPublisher);
        when(queryBus.send(any())).thenAnswer(invocation -> resultFor(invocation.getArgument(0)));
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-1")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-8")
    @DisplayName("신규 사용자 메시지는 양쪽 목록을 갱신하고 발신자 아닌 상대의 전체 안 읽은 수만 갱신한다")
    void handle_userMessageCreated_publishesBothSummariesAndCounterpartTotalOnly() {
        listener.handle(new ChatUserMessageCreated(501L, 101L));

        verify(snapshotPublisher).publishRoomSummaryUpdated(101L, 5L, realtime(101L).roomSummary());
        verify(snapshotPublisher).publishRoomSummaryUpdated(202L, 5L, realtime(202L).roomSummary());
        verify(snapshotPublisher).publishTotalUnreadCountUpdated(202L, 5L, 9);
        verify(snapshotPublisher, never()).publishTotalUnreadCountUpdated(eq(101L), anyLong(), anyInt());
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-5")
    @DisplayName("알림 변경은 요청 회원에게 최신 방 상태와 목록 행만 발행한다")
    void handle_notificationChanged_publishesRoomStateAndSummaryToMemberOnly() {
        listener.handle(new ChatRoomNotificationChanged(5L, 101L));

        verify(snapshotPublisher).publishRoomSummaryUpdated(101L, 5L, realtime(101L).roomSummary());
        verify(snapshotPublisher, never()).publishTotalUnreadCountUpdated(anyLong(), anyLong(), anyInt());
        ChatRoomEvent<?> event = captureRoomEvent("101");
        assertEquals(ChatRoomEventType.ROOM_STATE_UPDATED, event.type());
        ChatRoomStateData data = assertInstanceOf(ChatRoomStateData.class, event.data());
        assertEquals(ChatRoomStateReason.NOTIFICATION_CHANGED, data.reason());
        assertEquals(true, data.notificationEnabled());
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @DisplayName("나가기는 actor의 목록 제거·총합과 남은 회원의 LEFT·방 상태를 발행한다")
    void handle_participantLeft_publishesActorAndRemainingMemberEvents() {
        listener.handle(new ChatRoomParticipantLeft(5L, 101L, 202L));

        verify(snapshotPublisher).publishTotalUnreadCountUpdated(101L, 5L, 4);
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate, times(3)).convertAndSendToUser(anyString(), anyString(), eventCaptor.capture());

        List<Object> events = eventCaptor.getAllValues();
        ChatUserEvent<?> removed = events.stream().filter(ChatUserEvent.class::isInstance)
                .map(ChatUserEvent.class::cast).findFirst().orElseThrow();
        assertEquals(ChatUserEventType.ROOM_REMOVED, removed.type());
        assertEquals(ChatRoomRemovedReason.MEMBER_LEFT,
                assertInstanceOf(ChatRoomRemovedData.class, removed.data()).reason());

        List<ChatRoomEvent<?>> roomEvents = new ArrayList<>();
        events.stream().filter(ChatRoomEvent.class::isInstance)
                .map(ChatRoomEvent.class::cast)
                .forEach(roomEvents::add);
        assertEquals(2, roomEvents.size());
        ChatCounterpartStatusData counterpart = roomEvents.stream()
                .filter(event -> event.type() == ChatRoomEventType.COUNTERPART_STATUS_CHANGED)
                .map(ChatRoomEvent::data).map(ChatCounterpartStatusData.class::cast)
                .findFirst().orElseThrow();
        assertEquals(new ChatCounterpartStatusData(101L, ChatCounterpartStatus.LEFT), counterpart);
        ChatRoomStateData state = roomEvents.stream()
                .filter(event -> event.type() == ChatRoomEventType.ROOM_STATE_UPDATED)
                .map(ChatRoomEvent::data).map(ChatRoomStateData.class::cast)
                .findFirst().orElseThrow();
        assertEquals(ChatRoomStateReason.PARTICIPANT_STATUS_CHANGED, state.reason());
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @DisplayName("남은 회원이 없으면 actor의 목록 제거·총합만 발행한다")
    void handle_participantLeftWithoutRemainingMember_skipsCounterpartEvents() {
        listener.handle(new ChatRoomParticipantLeft(5L, 101L, null));

        verify(snapshotPublisher).publishTotalUnreadCountUpdated(101L, 5L, 4);
        verify(messagingTemplate).convertAndSendToUser(eq("101"), eq("/queue/chat-rooms"), any());
        verifyNoMoreInteractions(messagingTemplate);
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-1")
    @Tag("AC:277-room-state-updated:AC-4")
    @Tag("AC:277-room-state-updated:AC-5")
    @DisplayName("약속 상태 변경은 현재 참여자별 최신 CH-2 상태로 ROOM_STATE_UPDATED를 발행한다")
    void handle_stateChanged_publishesAppointmentReasonToCurrentParticipants() {
        listener.handle(new ChatRoomStateChanged(List.of(5L), ChatRoomStateChangeReason.APPOINTMENT_CHANGED));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate, times(2)).convertAndSendToUser(anyString(), eq("/queue/chat-rooms/5"),
                eventCaptor.capture());
        List<Object> events = eventCaptor.getAllValues();
        assertEquals(List.of("101", "202"), mockingDetails(messagingTemplate).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("convertAndSendToUser"))
                .map(invocation -> invocation.getArgument(0, String.class)).toList());
        for (Object capturedEvent : events) {
            ChatRoomEvent<?> event = assertInstanceOf(ChatRoomEvent.class, capturedEvent);
            assertEquals(ChatRoomEventType.ROOM_STATE_UPDATED, event.type());
            ChatRoomStateData data = assertInstanceOf(ChatRoomStateData.class, event.data());
            assertEquals(ChatRoomStateReason.APPOINTMENT_CHANGED, data.reason());
        }
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-7")
    @Tag("AC:277-room-state-updated:AC-7")
    @DisplayName("모든 의미 이벤트 listener는 AFTER_COMMIT이며 fallback을 사용하지 않는다")
    void handlers_runAfterCommitWithoutFallback() throws NoSuchMethodException {
        for (Class<?> eventType : List.of(ChatUserMessageCreated.class,
                ChatRoomNotificationChanged.class, ChatRoomParticipantLeft.class, ChatRoomStateChanged.class)) {
            Method method = ChatRoomStateEventListener.class.getDeclaredMethod("handle", eventType);
            TransactionalEventListener annotation = method.getAnnotation(TransactionalEventListener.class);
            assertEquals(TransactionPhase.AFTER_COMMIT, annotation.phase());
            assertFalse(annotation.fallbackExecution());
        }
    }

    private Object resultFor(Object query) {
        if (query instanceof GetServerChatMessageDeliveryQuery) {
            ChatMessageResult message = new ChatMessageResult(501L, 5L, 101L, ChatMessageType.TEXT,
                    new TextMessageContentResult("메시지", false), "client-id", NOW);
            return new ChatMessageDeliveryResult(message, List.of(101L, 202L));
        }
        if (query instanceof GetChatRoomRealtimeDeliveryQuery realtimeQuery) {
            return realtime(realtimeQuery.viewerMemberId());
        }
        if (query instanceof GetChatRoomDetailQuery detailQuery) {
            boolean counterpartLeft = detailQuery.viewerId().equals(202L);
            return new ChatRoomDetailResult(5L, 1L,
                    counterpartLeft ? ChatRoomAccessStatus.READ_ONLY : ChatRoomAccessStatus.OPEN,
                    counterpartLeft ? ChatInputDisabledReason.COUNTERPART_LEFT : null,
                    new CounterpartDetail(counterpartLeft ? 101L : 202L, "상대", 3, counterpartLeft),
                    true, ChatRoomLeaveImpact.NONE, 117L, usageStatus());
        }
        if (query instanceof GetChatTotalUnreadCountQuery) {
            return 4;
        }
        if (query instanceof GetChatRoomStateDeliveriesQuery) {
            return List.of(
                    new ChatRoomStateDeliveryResult(101L, detail(101L)),
                    new ChatRoomStateDeliveryResult(202L, detail(202L)));
        }
        throw new AssertionError("예상하지 못한 query: " + query);
    }

    private static ChatRoomDetailResult detail(Long viewerId) {
        boolean counterpartLeft = viewerId.equals(202L);
        return new ChatRoomDetailResult(5L, 1L,
                counterpartLeft ? ChatRoomAccessStatus.READ_ONLY : ChatRoomAccessStatus.OPEN,
                counterpartLeft ? ChatInputDisabledReason.COUNTERPART_LEFT : null,
                new CounterpartDetail(counterpartLeft ? 101L : 202L, "상대", 3, counterpartLeft),
                true, ChatRoomLeaveImpact.NONE, 117L, usageStatus());
    }

    private static ChatMemberUsageStatus usageStatus() {
        return new ChatMemberUsageStatus(new ChatNoShowSummary(0, 0), 0, null);
    }

    private static ChatRoomRealtimeDeliveryResult realtime(Long viewerId) {
        int total = viewerId.equals(101L) ? 4 : 9;
        return new ChatRoomRealtimeDeliveryResult(summary(viewerId), total);
    }

    private static ChatRoomSummaryResult summary(Long viewerId) {
        Long counterpartId = viewerId.equals(101L) ? 202L : 101L;
        return new ChatRoomSummaryResult(5L, 1L,
                new ChatRoomCounterpartSummary(counterpartId, "상대", false),
                new ChatRoomPostSummary(10L, "post/10.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(501L, "메시지", NOW), viewerId.equals(101L) ? 0 : 3, true);
    }

    private ChatRoomEvent<?> captureRoomEvent(String recipient) {
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSendToUser(eq(recipient), eq("/queue/chat-rooms/5"),
                eventCaptor.capture());
        return assertInstanceOf(ChatRoomEvent.class, eventCaptor.getValue());
    }
}
