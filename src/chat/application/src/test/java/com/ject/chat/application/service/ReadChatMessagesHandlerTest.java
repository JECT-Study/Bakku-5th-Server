package com.ject.chat.application.service;

import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("175-chat-message-read")
class ReadChatMessagesHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long MEMBER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-29T06:00:00Z");

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private ReadChatMessagesHandler handler;

    @BeforeEach
    void setUp() {
        roomRepository.room = room(null, null);
        handler = createHandler();
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-1")
    @DisplayName("없는 방은 CHAT_001이고 저장과 집계를 수행하지 않는다")
    void read_missingRoom_throwsChat001() {
        roomRepository.room = null;

        assertChatError(ChatErrorCode.CHAT_ROOM_NOT_FOUND, () -> handler.handle(command(121L)));

        assertEquals(0, roomRepository.saveCount);
        assertEquals(0, messageRepository.countCalls);
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-1")
    @DisplayName("현재 참여자가 아니거나 이미 나간 회원은 CHAT_002다")
    void read_nonParticipantOrLeft_throwsChat002() {
        assertChatError(ChatErrorCode.NOT_CHAT_PARTICIPANT,
                () -> handler.handle(new ReadChatMessagesCommand(ROOM_ID, 303L, 121L)));

        roomRepository.room = room(NOW, null);
        assertChatError(ChatErrorCode.NOT_CHAT_PARTICIPANT, () -> handler.handle(command(121L)));
        assertEquals(0, roomRepository.saveCount);
        assertEquals(0, messageRepository.countCalls);
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-2")
    @DisplayName("없거나 다른 방의 메시지 ID는 CHAT_007이고 읽음 위치를 바꾸지 않는다")
    void read_messageNotInRoom_throwsChat007() {
        messageRepository.messageInRoom = false;

        assertChatError(ChatErrorCode.MESSAGE_NOT_IN_ROOM, () -> handler.handle(command(121L)));

        assertEquals(0, roomRepository.saveCount);
        assertEquals(0, messageRepository.countCalls);
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-3")
    @Tag("AC:175-chat-message-read:AC-4")
    @Tag("AC:175-chat-message-read:AC-6")
    @DisplayName("최초 읽음 위치를 저장하고 실제 위치 기준 안 읽은 수를 반환한다")
    void read_firstPosition_savesAndReturnsUnreadCount() {
        messageRepository.unreadCount = 4;

        ReadMessagesResult result = handler.handle(command(121L));

        assertEquals(new ReadMessagesResult(ROOM_ID, 121L, 4, true), result);
        assertEquals(1, roomRepository.saveCount);
        assertEquals(121L, roomRepository.room.currentParticipantOf(MEMBER_ID).getLastReadMessageId());
        assertEquals(ROOM_ID, messageRepository.countRoomId);
        assertEquals(MEMBER_ID, messageRepository.countMemberId);
        assertEquals(121L, messageRepository.countLastReadMessageId);
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-3")
    @Tag("AC:175-chat-message-read:AC-4")
    @DisplayName("더 큰 요청은 전진하고 작은 stale 요청은 저장 없이 기존 위치로 집계한다")
    void read_monotonicPosition_usesActualStoredPosition() {
        roomRepository.room = room(null, 120L);
        ReadMessagesResult advanced = handler.handle(command(130L));

        assertEquals(130L, advanced.lastReadMessageId());
        org.junit.jupiter.api.Assertions.assertTrue(advanced.advanced());
        assertEquals(1, roomRepository.saveCount);

        roomRepository.saveCount = 0;
        ReadMessagesResult stale = handler.handle(command(121L));

        assertEquals(130L, stale.lastReadMessageId());
        org.junit.jupiter.api.Assertions.assertFalse(stale.advanced());
        assertEquals(0, roomRepository.saveCount);
        assertEquals(130L, messageRepository.countLastReadMessageId);
        assertEquals(2, messageRepository.countCalls);
    }

    @Test
    @Tag("AC:175-chat-message-read:AC-5")
    @DisplayName("참여자 저장 실패 시 안 읽은 수를 집계하지 않는다")
    void read_roomSaveFailure_doesNotCountUnreadMessages() {
        roomRepository.saveFailure = new IllegalStateException("참여자 저장 실패");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> handler.handle(command(121L)));

        assertEquals("참여자 저장 실패", exception.getMessage());
        assertEquals(0, messageRepository.countCalls);
    }

    private ReadChatMessagesHandler createHandler() {
        try {
            Constructor<?> constructor = ReadChatMessagesHandler.class.getDeclaredConstructors()[0];
            Object[] arguments = java.util.Arrays.stream(constructor.getParameterTypes()).map(type -> {
                if (type == ChatRoomRepository.class) return roomRepository;
                if (type == ChatMessageRepository.class) return messageRepository;
                throw new IllegalStateException("알 수 없는 Handler 의존성: " + type.getName());
            }).toArray();
            return (ReadChatMessagesHandler) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void assertChatError(ChatErrorCode expected, Runnable action) {
        ChatException exception = assertThrows(ChatException.class, action::run);
        assertEquals(expected, exception.getErrorCode());
    }

    private static ReadChatMessagesCommand command(Long lastReadMessageId) {
        return new ReadChatMessagesCommand(ROOM_ID, MEMBER_ID, lastReadMessageId);
    }

    private static ChatRoom room(Instant memberLeftAt, Long memberLastReadMessageId) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, MEMBER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, MEMBER_ID, ChatParticipantRole.REQUESTER, memberLeftAt,
                        true, memberLastReadMessageId, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER, null,
                        true, null, NOW, NOW)), NOW, NOW);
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
        @Override public List<ChatRoom> findAllByPostIdIn(java.util.Collection<Long> postIds) { return List.of(); }
    }

    private static class FakeChatMessageRepository implements ChatMessageRepository {
        boolean messageInRoom = true;
        int unreadCount;
        int countCalls;
        Long countRoomId;
        Long countMemberId;
        Long countLastReadMessageId;

        @Override public ChatMessage save(ChatMessage message) { return message; }
        @Override public Optional<ChatMessage> findById(Long id) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId,
                                                                                    String clientMessageId) {
            return Optional.empty();
        }
        @Override public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) {
            return List.of();
        }
        @Override public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) { return messageInRoom; }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) {
            countCalls++;
            countRoomId = chatRoomId;
            countMemberId = memberId;
            countLastReadMessageId = lastReadMessageId;
            return unreadCount;
        }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId,
                com.ject.chat.domain.domain.message.CardType cardType, Long targetId) { return Optional.empty(); }
    }
}
