package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.chat.application.dto.LeaveChatRoomResult;
import com.ject.chat.application.dto.command.LeaveChatRoomCommand;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.application.event.ChatRoomParticipantLeft;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.SystemMessageCode;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.chat.ChatRoomLeft;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("183-chatroom-exit-exchange")
class LeaveChatRoomHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long EXCHANGE_ID = 1L;
    private static final Long REQUESTER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-29T06:00:00Z");

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final FakeChatExchangePort exchangePort = new FakeChatExchangePort();
    private final RecordingEventPublisher eventPublisher = new RecordingEventPublisher();
    private LeaveChatRoomHandler handler;

    @BeforeEach
    void setUp() {
        roomRepository.add(room(ROOM_ID, 10L, REQUESTER_ID, COUNTERPART_ID, null, true));
        handler = new LeaveChatRoomHandler(roomRepository, messageRepository, exchangePort,
                new ServiceTime(Clock.fixed(NOW, ZoneOffset.UTC)), eventPublisher);
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-1")
    @Tag("AC:183-chatroom-exit-exchange:AC-7")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @DisplayName("확정 약속이 없으면 방을 잠그고 본인만 퇴장시키며 상대 퇴장 메시지를 한 건 남긴다")
    void handle_withoutConfirmedAppointment_leavesAndSavesCounterpartLeftMessage() {
        exchangePort.result = new ChatLeaveExchangeResult(ChatLeaveExchangeAction.NONE, List.of());

        LeaveChatRoomResult result = handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertEquals(new LeaveChatRoomResult(ROOM_ID, false, false), result);
        assertEquals(1, roomRepository.lockCount);
        ChatParticipant requester = roomRepository.rooms.get(ROOM_ID).participantHistoryOf(REQUESTER_ID);
        assertEquals(NOW, requester.getLeftAt());
        assertFalse(requester.isNotificationEnabled());
        assertEquals(117L, requester.getLastReadMessageId());
        assertEquals(List.of(SystemMessageCode.COUNTERPART_LEFT), messageRepository.systemCodes());
        assertEquals(List.of(new ChatMessageChanged(1L, ChatMessageChangeType.CREATED)),
                eventPublisher.messageChanges());
        assertEquals(List.of(new ChatRoomParticipantLeft(ROOM_ID, REQUESTER_ID, COUNTERPART_ID)),
                eventPublisher.participantLeftEvents());
    }

    @Test
    @DisplayName("나가면 나간 사람의 그 방 알림을 지우도록 알린다")
    void handle_publishesChatRoomLeft() {
        handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertEquals(List.of(new ChatRoomLeft(ROOM_ID, REQUESTER_ID, NOW)), eventPublisher.chatRoomLeftEvents());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-3")
    @DisplayName("질문 전 확정 약속을 취소한 결과는 appointmentCanceled만 true다")
    void handle_appointmentCanceled_returnsCanceledFlag() {
        exchangePort.result = new ChatLeaveExchangeResult(ChatLeaveExchangeAction.APPOINTMENT_CANCELED, List.of());

        LeaveChatRoomResult result = handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertTrue(result.appointmentCanceled());
        assertFalse(result.penaltyApplied());
        assertEquals(List.of(SystemMessageCode.COUNTERPART_LEFT), messageRepository.systemCodes());
        assertEquals(1, eventPublisher.messageChanges().size());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-8")
    @Tag("AC:183-chatroom-exit-exchange:AC-9")
    @DisplayName("자동 완료의 다른 방 안내는 semantic event 경로에 맡기고 현재 방 퇴장과 상대 알림만 처리한다")
    void handle_exchangeCompleted_delegatesOtherRoomsAndNotifiesCounterpart() {
        ChatRoom other = room(6L, 10L, 303L, 404L, null, true);
        roomRepository.add(other);
        roomRepository.completedRooms = List.of(roomRepository.rooms.get(ROOM_ID), other, other);
        exchangePort.result = new ChatLeaveExchangeResult(ChatLeaveExchangeAction.EXCHANGE_COMPLETED,
                List.of(10L, 20L));

        LeaveChatRoomResult result = handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertFalse(result.appointmentCanceled());
        assertEquals(List.of(SystemMessageCode.COUNTERPART_LEFT), messageRepository.systemCodes());
        NotificationRequested event = eventPublisher.events.stream()
                .filter(NotificationRequested.class::isInstance)
                .map(NotificationRequested.class::cast)
                .findFirst().orElseThrow();
        assertEquals(NotificationType.AUTO_COMPLETED, event.type());
        assertEquals(List.of(COUNTERPART_ID), event.receiverIds());
        assertEquals(REQUESTER_ID, event.senderId());
        assertEquals(ROOM_ID, event.target().id());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-9")
    @DisplayName("자동 완료되어도 상대가 방 알림을 꺼으면 알림 이벤트를 발행하지 않는다")
    void handle_exchangeCompletedWithNotificationOff_doesNotPublishNotification() {
        roomRepository.rooms.clear();
        roomRepository.add(room(ROOM_ID, 10L, REQUESTER_ID, COUNTERPART_ID, null, false));
        exchangePort.result = new ChatLeaveExchangeResult(ChatLeaveExchangeAction.EXCHANGE_COMPLETED, List.of(10L));

        handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertTrue(eventPublisher.events.stream().noneMatch(NotificationRequested.class::isInstance));
        assertEquals(1, eventPublisher.messageChanges().size());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-10")
    @Tag("AC:183-chatroom-exit-exchange:AC-12")
    @DisplayName("없는 방과 이미 나간 방은 구분하고 exchange나 메시지 부수 효과를 남기지 않는다")
    void handle_missingOrAlreadyLeft_throwsWithoutSideEffects() {
        ChatException missing = assertThrows(ChatException.class,
                () -> handler.handle(new LeaveChatRoomCommand(999L, REQUESTER_ID)));
        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, missing.getErrorCode());

        roomRepository.rooms.put(ROOM_ID, room(ROOM_ID, 10L, REQUESTER_ID, COUNTERPART_ID, NOW, true));
        ChatException alreadyLeft = assertThrows(ChatException.class,
                () -> handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID)));
        assertEquals(ChatErrorCode.ALREADY_LEFT, alreadyLeft.getErrorCode());
        assertEquals(0, exchangePort.leaveCount);
        assertTrue(messageRepository.messages.isEmpty());
        assertTrue(eventPublisher.events.isEmpty());
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @DisplayName("상대가 이미 나간 방을 나가면 남은 회원 없이 퇴장 의미 이벤트를 발행한다")
    void handle_counterpartAlreadyLeft_publishesParticipantLeftWithoutRemainingMember() {
        roomRepository.rooms.put(ROOM_ID, roomWithCounterpartLeft());

        handler.handle(new LeaveChatRoomCommand(ROOM_ID, REQUESTER_ID));

        assertEquals(List.of(new ChatRoomParticipantLeft(ROOM_ID, REQUESTER_ID, null)),
                eventPublisher.participantLeftEvents());
    }

    private static ChatRoom room(Long roomId, Long postId, Long requesterId, Long ownerId,
                                 Instant requesterLeftAt, boolean ownerNotificationEnabled) {
        return ChatRoom.of(roomId, EXCHANGE_ID, postId, requesterId, List.of(
                ChatParticipant.of(roomId * 10, roomId, requesterId, ChatParticipantRole.REQUESTER,
                        requesterLeftAt, true, 117L, NOW, NOW),
                ChatParticipant.of(roomId * 10 + 1, roomId, ownerId, ChatParticipantRole.OWNER,
                        null, ownerNotificationEnabled, 90L, NOW, NOW)), NOW, NOW);
    }

    private static ChatRoom roomWithCounterpartLeft() {
        return ChatRoom.of(ROOM_ID, EXCHANGE_ID, 10L, REQUESTER_ID, List.of(
                ChatParticipant.of(50L, ROOM_ID, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        null, true, 117L, NOW, NOW),
                ChatParticipant.of(51L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER,
                        NOW.minusSeconds(1), false, 90L, NOW, NOW)), NOW, NOW);
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private final Map<Long, ChatRoom> rooms = new LinkedHashMap<>();
        private List<ChatRoom> completedRooms = List.of();
        private int lockCount;
        void add(ChatRoom room) { rooms.put(room.getId(), room); }
        @Override public ChatRoom save(ChatRoom room) { rooms.put(room.getId(), room); return room; }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(rooms.get(id)); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { lockCount++; return findById(id); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return completedRooms; }
    }

    private static final class FakeChatMessageRepository implements ChatMessageRepository {
        private final List<ChatMessage> messages = new ArrayList<>();
        @Override public ChatMessage save(ChatMessage message) {
            ChatMessage saved = ChatMessage.of((long) messages.size() + 1, message.getChatRoomId(),
                    message.getSenderUserId(), message.getType(), message.getContent(), message.getClientMessageId(),
                    message.getRequestFingerprint(), message.getServerEventKey(), NOW, NOW);
            messages.add(saved);
            return saved;
        }
        List<SystemMessageCode> systemCodes() {
            return messages.stream().map(ChatMessage::getContent).map(SystemContent.class::cast)
                    .map(SystemContent::code).toList();
        }
        @Override public Optional<ChatMessage> findById(Long id) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId) { return Optional.empty(); }
        @Override public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) { return List.of(); }
        @Override public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) { return false; }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) { return 0; }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId,
                com.ject.chat.domain.domain.message.CardType cardType, Long targetId) { return Optional.empty(); }
    }

    private static final class FakeChatExchangePort implements ChatExchangePort {
        private ChatLeaveExchangeResult result = new ChatLeaveExchangeResult(ChatLeaveExchangeAction.NONE, List.of());
        private int leaveCount;
        @Override public ChatExchangeState getExchangeState(Long exchangeId, Long viewerId) { throw new UnsupportedOperationException(); }
        @Override public ChatLeaveExchangeResult leave(Long exchangeId, Long leavingMemberId) { leaveCount++; return result; }
    }

    private static final class RecordingEventPublisher implements ApplicationEventPublisher {
        private final List<Object> events = new ArrayList<>();
        @Override public void publishEvent(Object event) { events.add(event); }
        private List<ChatMessageChanged> messageChanges() {
            return events.stream().filter(ChatMessageChanged.class::isInstance)
                    .map(ChatMessageChanged.class::cast).toList();
        }
        private List<ChatRoomLeft> chatRoomLeftEvents() {
            return events.stream().filter(ChatRoomLeft.class::isInstance)
                    .map(ChatRoomLeft.class::cast).toList();
        }
        private List<ChatRoomParticipantLeft> participantLeftEvents() {
            return events.stream().filter(ChatRoomParticipantLeft.class::isInstance)
                    .map(ChatRoomParticipantLeft.class::cast).toList();
        }
    }
}
