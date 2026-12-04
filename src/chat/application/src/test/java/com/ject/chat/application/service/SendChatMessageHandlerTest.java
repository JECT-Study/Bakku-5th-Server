package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMessageSendType;
import com.ject.chat.application.dto.ChatPlace;
import com.ject.chat.application.dto.command.SendChatMessageCommand;
import com.ject.chat.application.event.ChatUserMessageCreated;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatMessageImagePort;
import com.ject.chat.application.port.ChatMessageImageRejectedException;
import com.ject.chat.application.port.ChatMessageSaveConflictException;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ImageContent;
import com.ject.chat.domain.domain.message.PlaceContent;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
class SendChatMessageHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long SENDER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final String CLIENT_MESSAGE_ID = "01933f5e-7b2a-7000-8000-000000000001";
    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final FakeChatMessageImagePort imagePort = new FakeChatMessageImagePort();
    private final FakeChatMemberPort memberPort = new FakeChatMemberPort();
    private final RecordingEventPublisher eventPublisher = new RecordingEventPublisher();
    private SendChatMessageHandler handler;

    @BeforeEach
    void setUp() {
        roomRepository.room = room(null, null, true, null);
        handler = createHandler();
    }

    @Test
    @DisplayName("없는 채팅방은 CHAT_001이다")
    void send_missingRoom_throwsChat001() {
        roomRepository.room = null;

        assertChatError(ChatErrorCode.CHAT_ROOM_NOT_FOUND, () -> handler.handle(textCommand("안녕하세요")));
    }

    @Test
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-11")
    @DisplayName("참여 이력이 없는 회원은 CHAT_002이고 본인이 나간 방은 CHAT_008이다")
    void send_nonParticipantAndLeftParticipant_areDistinguished() {
        assertChatError(ChatErrorCode.NOT_CHAT_PARTICIPANT,
                () -> handler.handle(new SendChatMessageCommand(ROOM_ID, 303L, CLIENT_MESSAGE_ID,
                        ChatMessageSendType.TEXT, "안녕하세요", null, null)));

        roomRepository.room = room(NOW, null, true, null);
        assertChatError(ChatErrorCode.ALREADY_LEFT, () -> handler.handle(textCommand("안녕하세요")));
    }

    @ParameterizedTest
    @EnumSource(value = ChatMessageSendType.class, names = {"SYSTEM", "CARD"})
    @DisplayName("SYSTEM·CARD는 CHAT_006이고 부수효과가 없다")
    void send_unsendableType_throwsChat006(ChatMessageSendType type) {
        assertChatError(ChatErrorCode.UNSENDABLE_MESSAGE_TYPE,
                () -> handler.handle(new SendChatMessageCommand(ROOM_ID, SENDER_ID, CLIENT_MESSAGE_ID,
                        type, null, null, null)));

        assertEquals(0, messageRepository.saveCount);
        assertEquals(0, imagePort.attachCount);
        assertEquals(0, roomRepository.saveCount);
        assertEquals(0, eventPublisher.events.size());
    }

    @Test
    @DisplayName("차단·탈퇴·양측 제한·상대 퇴장을 각각 승인된 오류로 거부한다")
    void send_disabledStates_useApprovedErrors() {
        memberPort.blocked = true;
        assertChatError(ChatErrorCode.BLOCKED_USER, () -> handler.handle(textCommand("차단")));
        memberPort.blocked = false;

        memberPort.counterpartWithdrawn = true;
        assertChatError(ChatErrorCode.COUNTERPART_WITHDRAWN, () -> handler.handle(textCommand("탈퇴")));
        memberPort.counterpartWithdrawn = false;

        memberPort.counterpartRestricted = true;
        assertChatError(ChatErrorCode.COUNTERPART_RESTRICTED, () -> handler.handle(textCommand("상대 제한")));
        memberPort.counterpartRestricted = false;

        memberPort.senderRestricted = true;
        assertChatError(ChatErrorCode.MEMBER_RESTRICTED, () -> handler.handle(textCommand("내 제한")));
        memberPort.senderRestricted = false;

        roomRepository.room = room(null, NOW, true, null);
        assertChatError(ChatErrorCode.COUNTERPART_LEFT, () -> handler.handle(textCommand("상대 퇴장")));
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-1")
    @DisplayName("TEXT를 한 번 저장하고 발신자 읽음 위치를 저장한다")
    void send_text_savesMessageAndAdvancesSenderReadPosition() {
        Long messageId = handler.handle(textCommand("  원문 공백 보존  "));

        assertEquals(501L, messageId);
        assertEquals(1, messageRepository.saveCount);
        TextContent content = assertInstanceOf(TextContent.class, messageRepository.messages.getFirst().getContent());
        assertEquals("  원문 공백 보존  ", content.text());
        assertEquals(false, content.externalTradeDetected());
        assertEquals(501L, roomRepository.room.currentParticipantOf(SENDER_ID).getLastReadMessageId());
        ChatUserMessageCreated stateEvent = eventPublisher.events.stream()
                .filter(ChatUserMessageCreated.class::isInstance)
                .map(ChatUserMessageCreated.class::cast)
                .findFirst().orElseThrow();
        assertEquals(new ChatUserMessageCreated(501L, SENDER_ID), stateEvent);
        NotificationRequested event = eventPublisher.events.stream()
                .filter(NotificationRequested.class::isInstance)
                .map(NotificationRequested.class::cast)
                .findFirst().orElseThrow();
        assertEquals(NotificationType.CHAT_MESSAGE, event.type());
        assertEquals(List.of(COUNTERPART_ID), event.receiverIds());
        assertEquals(SENDER_ID, event.senderId());
        assertEquals(NotificationTargetType.CHAT_ROOM, event.target().type());
        assertEquals(ROOM_ID, event.target().id());
    }

    @Test
    @DisplayName("IMAGE는 확정 key 순서를 보존해 저장한다")
    void send_image_attachesAndSavesFinalKeysInOrder() {
        imagePort.attachedKeys = List.of("chat/5/b.jpg", "chat/5/a.jpg");

        Long messageId = handler.handle(imageCommand(List.of("chat/tmp/101/b.jpg", "chat/tmp/101/a.jpg")));

        assertEquals(501L, messageId);
        assertEquals(List.of("chat/tmp/101/b.jpg", "chat/tmp/101/a.jpg"), imagePort.requestedKeys);
        ImageContent content = assertInstanceOf(ImageContent.class, messageRepository.messages.getFirst().getContent());
        assertEquals(List.of("chat/5/b.jpg", "chat/5/a.jpg"), content.imageUrls());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-5")
    @DisplayName("PLACE를 한 번 저장하고 발신자 읽음 위치와 알림을 갱신한다")
    void send_place_savesMessageAndAdvancesSenderReadPosition() {
        Long messageId = handler.handle(placeCommand("홍대입구역", "서울 마포구", 37.5571, 126.9245));

        assertEquals(501L, messageId);
        assertEquals(1, messageRepository.saveCount);
        PlaceContent content = assertInstanceOf(PlaceContent.class, messageRepository.messages.getFirst().getContent());
        assertEquals("홍대입구역", content.name());
        assertEquals("서울 마포구", content.address());
        assertEquals(37.5571, content.latitude());
        assertEquals(126.9245, content.longitude());
        assertEquals(501L, roomRepository.room.currentParticipantOf(SENDER_ID).getLastReadMessageId());
        assertEquals(List.of(new ChatUserMessageCreated(501L, SENDER_ID)),
                eventPublisher.eventsOf(ChatUserMessageCreated.class));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-8")
    @DisplayName("같은 PLACE 재전송은 한 행으로 수렴하고 다른 좌표 재사용은 CHAT_012다")
    void send_placeRetry_isIdempotentAndRejectsChangedCoordinates() {
        Long first = handler.handle(placeCommand("홍대입구역", null, 37.5571, 126.9245));
        Long second = handler.handle(placeCommand("홍대입구역", null, 37.5571, 126.9245));

        assertEquals(first, second);
        assertEquals(1, messageRepository.saveCount);
        assertEquals(1, roomRepository.saveCount);
        assertEquals(1, eventPublisher.eventsOf(ChatUserMessageCreated.class).size());
        assertChatError(ChatErrorCode.CLIENT_MESSAGE_CONFLICT,
                () -> handler.handle(placeCommand("홍대입구역", null, 37.5572, 126.9245)));
    }

    @Test
    @DisplayName("이미지 key 거부는 CHAT_013으로 변환하고 메시지를 저장하지 않는다")
    void send_rejectedImage_throwsChat013() {
        imagePort.rejection = new ChatMessageImageRejectedException(2, "post/tmp/101/a.jpg");

        assertChatError(ChatErrorCode.INVALID_IMAGE_KEY,
                () -> handler.handle(imageCommand(List.of("chat/tmp/101/a.jpg", "post/tmp/101/a.jpg"))));
        assertEquals(0, messageRepository.saveCount);
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-8")
    @DisplayName("같은 UUID와 같은 payload 재요청은 기존 ID를 반환하고 부수효과를 반복하지 않는다")
    void send_sameIdempotencyKeyAndPayload_returnsExistingMessage() {
        Long first = handler.handle(textCommand("같은 메시지"));
        Long second = handler.handle(textCommand("같은 메시지"));

        assertEquals(first, second);
        assertEquals(1, messageRepository.saveCount);
        assertEquals(1, roomRepository.saveCount);
        assertEquals(1, eventPublisher.eventsOf(ChatUserMessageCreated.class).size());
    }

    @Test
    @DisplayName("같은 IMAGE 요청 재시도는 임시 key fingerprint로 수렴하고 이미지를 다시 확정하지 않는다")
    void send_sameImageRetry_returnsExistingWithoutReattaching() {
        List<String> temporaryKeys = List.of("chat/tmp/101/a.jpg");

        Long first = handler.handle(imageCommand(temporaryKeys));
        Long second = handler.handle(imageCommand(temporaryKeys));

        assertEquals(first, second);
        assertEquals(1, imagePort.attachCount);
        assertEquals(1, messageRepository.saveCount);
        assertEquals(1, roomRepository.saveCount);
        assertEquals(1, eventPublisher.eventsOf(ChatUserMessageCreated.class).size());
    }

    @Test
    @DisplayName("같은 발신자 UUID를 다른 payload에 재사용하면 CHAT_012이다")
    void send_sameIdempotencyKeyWithDifferentPayload_throwsChat012() {
        handler.handle(textCommand("처음 내용"));

        assertChatError(ChatErrorCode.CLIENT_MESSAGE_CONFLICT,
                () -> handler.handle(textCommand("바뀐 내용")));
        assertEquals(1, messageRepository.saveCount);
    }

    @Test
    @DisplayName("다른 방 동시 요청이 DB unique에서 패하면 CHAT_012로 변환한다")
    void send_crossRoomUniqueRace_mapsConflictToChat012() {
        messageRepository.saveFailure = new ChatMessageSaveConflictException(SENDER_ID, CLIENT_MESSAGE_ID);

        assertChatError(ChatErrorCode.CLIENT_MESSAGE_CONFLICT,
                () -> handler.handle(textCommand("현재 방 메시지")));
        assertEquals(0, roomRepository.saveCount);
        assertEquals(0, eventPublisher.events.size());
    }

    @Test
    @DisplayName("이미지 확정 뒤 DB 저장 실패 시 확정 이미지를 보상 삭제한다")
    void send_messageSaveFailure_discardsAttachedImages() {
        imagePort.attachedKeys = List.of("chat/5/a.jpg");
        messageRepository.saveFailure = new IllegalStateException("DB 저장 실패");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> handler.handle(imageCommand(List.of("chat/tmp/101/a.jpg"))));

        assertEquals("DB 저장 실패", exception.getMessage());
        assertEquals(List.of("chat/5/a.jpg"), imagePort.discardedKeys);
    }

    @Test
    @DisplayName("이미지와 메시지 저장 뒤 참여자 저장이 실패해도 확정 이미지를 보상 삭제한다")
    void send_roomSaveFailure_discardsAttachedImages() {
        imagePort.attachedKeys = List.of("chat/5/a.jpg");
        roomRepository.saveFailure = new IllegalStateException("참여자 저장 실패");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> handler.handle(imageCommand(List.of("chat/tmp/101/a.jpg"))));

        assertEquals("참여자 저장 실패", exception.getMessage());
        assertEquals(List.of("chat/5/a.jpg"), imagePort.discardedKeys);
        assertEquals(0, eventPublisher.events.size());
    }

    @Test
    @DisplayName("이미지 보상 삭제 실패는 원래 저장 예외의 suppressed로 남긴다")
    void send_compensationFailure_isSuppressedOnOriginalFailure() {
        messageRepository.saveFailure = new IllegalStateException("원래 DB 실패");
        imagePort.discardFailure = new IllegalStateException("보상 삭제 실패");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> handler.handle(imageCommand(List.of("chat/tmp/101/a.jpg"))));

        assertEquals("원래 DB 실패", exception.getMessage());
        assertEquals(1, exception.getSuppressed().length);
        assertEquals("보상 삭제 실패", exception.getSuppressed()[0].getMessage());
    }

    @Test
    @DisplayName("상대 방 알림이 꺼져도 상태 동기화 이벤트는 발행하고 푸시 요청만 생략한다")
    void send_counterpartNotificationDisabled_publishesStateEventOnly() {
        roomRepository.room = room(null, null, false, null);

        handler.handle(textCommand("알림 끔"));

        assertEquals(List.of(new ChatUserMessageCreated(501L, SENDER_ID)),
                eventPublisher.eventsOf(ChatUserMessageCreated.class));
        assertEquals(0, eventPublisher.eventsOf(NotificationRequested.class).size());
    }

    private SendChatMessageHandler createHandler() {
        try {
            Constructor<?> constructor = SendChatMessageHandler.class.getDeclaredConstructors()[0];
            Object[] arguments = java.util.Arrays.stream(constructor.getParameterTypes()).map(type -> {
                if (type == ChatRoomRepository.class) return roomRepository;
                if (type == ChatMessageRepository.class) return messageRepository;
                if (type == ChatMessageImagePort.class) return imagePort;
                if (type == ChatRoomMessageAccessPolicy.class) return new ChatRoomMessageAccessPolicy(memberPort);
                if (type == ApplicationEventPublisher.class) return eventPublisher;
                throw new IllegalStateException("알 수 없는 Handler 의존성: " + type.getName());
            }).toArray();
            return (SendChatMessageHandler) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void assertChatError(ChatErrorCode expected, Runnable action) {
        ChatException exception = assertThrows(ChatException.class, action::run);
        assertEquals(expected, exception.getErrorCode());
    }

    private static SendChatMessageCommand textCommand(String text) {
        return new SendChatMessageCommand(ROOM_ID, SENDER_ID, CLIENT_MESSAGE_ID, ChatMessageSendType.TEXT,
                text, null, null);
    }

    private static SendChatMessageCommand imageCommand(List<String> imageKeys) {
        return new SendChatMessageCommand(ROOM_ID, SENDER_ID, CLIENT_MESSAGE_ID, ChatMessageSendType.IMAGE,
                null, imageKeys, null);
    }

    private static SendChatMessageCommand placeCommand(String name, String address,
                                                        double latitude, double longitude) {
        return new SendChatMessageCommand(ROOM_ID, SENDER_ID, CLIENT_MESSAGE_ID, ChatMessageSendType.PLACE,
                null, null, new ChatPlace(name, address, latitude, longitude));
    }

    private static ChatRoom room(Instant senderLeftAt, Instant counterpartLeftAt,
                                 boolean counterpartNotificationEnabled, Long senderLastReadMessageId) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, SENDER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, SENDER_ID, ChatParticipantRole.REQUESTER, senderLeftAt,
                        true, senderLastReadMessageId, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER, counterpartLeftAt,
                        counterpartNotificationEnabled, null, NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        int saveCount;
        RuntimeException saveFailure;
        @Override public ChatRoom save(ChatRoom chatRoom) {
            if (saveFailure != null) throw saveFailure;
            saveCount++;
            room = chatRoom;
            return chatRoom;
        }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }

    private static class FakeChatMessageRepository implements ChatMessageRepository {
        final List<ChatMessage> messages = new ArrayList<>();
        int saveCount;
        RuntimeException saveFailure;
        @Override public ChatMessage save(ChatMessage message) {
            if (saveFailure != null) throw saveFailure;
            saveCount++;
            ChatMessage saved = ChatMessage.of(500L + saveCount, message.getChatRoomId(), message.getSenderUserId(),
                    message.getType(), message.getContent(), message.getClientMessageId(),
                    message.getRequestFingerprint(), NOW, NOW);
            messages.add(saved);
            return saved;
        }
        @Override public Optional<ChatMessage> findById(Long id) {
            return messages.stream().filter(message -> message.getId().equals(id)).findFirst();
        }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId,
                                                                                    String clientMessageId) {
            return messages.stream().filter(message -> senderUserId.equals(message.getSenderUserId()))
                    .filter(message -> clientMessageId.equals(message.getClientMessageId())).findFirst();
        }
        @Override public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) {
            return messages;
        }
        @Override public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) { return false; }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) { return 0; }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId,
                com.ject.chat.domain.domain.message.CardType cardType, Long targetId) { return Optional.empty(); }
    }

    private static class FakeChatMessageImagePort implements ChatMessageImagePort {
        List<String> attachedKeys = List.of("chat/5/a.jpg");
        List<String> requestedKeys = List.of();
        List<String> discardedKeys = List.of();
        int attachCount;
        ChatMessageImageRejectedException rejection;
        RuntimeException discardFailure;
        @Override public List<String> attachToChat(Long uploaderId, Long chatRoomId, List<String> imageKeys) {
            attachCount++;
            requestedKeys = List.copyOf(imageKeys);
            if (rejection != null) throw rejection;
            return attachedKeys;
        }
        @Override public void discardFromChat(Long chatRoomId, List<String> imageKeys) {
            if (discardFailure != null) throw discardFailure;
            discardedKeys = List.copyOf(imageKeys);
        }
    }

    private static class FakeChatMemberPort implements ChatMemberPort {
        boolean blocked;
        boolean counterpartWithdrawn;
        boolean senderRestricted;
        boolean counterpartRestricted;
        @Override public ChatMemberInfo getSummary(Long memberId) {
            return new ChatMemberInfo(memberId, "상대", 0, counterpartWithdrawn);
        }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
            return memberIds.stream().map(this::getSummary).toList();
        }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return blocked; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) { return List.of(); }
        @Override public ChatMemberRestriction getRestriction(Long memberId) {
            return new ChatMemberRestriction(memberId.equals(SENDER_ID) ? senderRestricted : counterpartRestricted);
        }
        @Override public com.ject.chat.application.dto.ChatMemberUsageStatus getUsageStatus(Long memberId) {
            return new com.ject.chat.application.dto.ChatMemberUsageStatus(
                    new com.ject.chat.application.dto.ChatNoShowSummary(0, 0), 0, null);
        }
    }

    private static class RecordingEventPublisher implements ApplicationEventPublisher {
        final List<Object> events = new ArrayList<>();
        @Override public void publishEvent(Object event) { events.add(event); }
        private <T> List<T> eventsOf(Class<T> type) {
            return events.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }
}
