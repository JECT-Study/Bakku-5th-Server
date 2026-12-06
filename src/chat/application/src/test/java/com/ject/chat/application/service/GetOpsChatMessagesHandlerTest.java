package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessagePage;
import com.ject.chat.application.dto.query.GetOpsChatMessagesQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageType;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GetOpsChatMessagesHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Instant NOW = Instant.parse("2026-12-06T00:00:00Z");

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private GetOpsChatMessagesHandler handler;

    @BeforeEach
    void setUp() {
        roomRepository.room = room();
        messageRepository.messages.clear();
        handler = new GetOpsChatMessagesHandler(roomRepository, messageRepository);
    }

    @Test
    @DisplayName("운영자는 나간 참여자가 있는 방도 최신순으로 조회한다")
    void handle_returnsMessagesWithoutParticipantValidation() {
        messageRepository.messages.addAll(List.of(message(1L), message(2L), message(3L)));

        ChatMessagePage page = handler.handle(new GetOpsChatMessagesQuery(ROOM_ID, null, 2));

        assertEquals(List.of(3L, 2L), page.content().stream().map(result -> result.messageId()).toList());
        assertEquals(2L, page.nextCursorMessageId());
        assertTrue(page.hasNext());
        assertEquals(3, messageRepository.requestedLimit);
    }

    @Test
    @DisplayName("메시지가 없는 기존 방은 빈 마지막 페이지를 반환한다")
    void handle_emptyRoom_returnsEmptyPage() {
        ChatMessagePage page = handler.handle(new GetOpsChatMessagesQuery(ROOM_ID, null, 30));

        assertTrue(page.content().isEmpty());
        assertNull(page.nextCursorMessageId());
        assertFalse(page.hasNext());
    }

    @Test
    @DisplayName("없는 방과 다른 방 메시지 cursor를 각 도메인 오류로 거절한다")
    void handle_rejectsMissingRoomAndOutsideCursor() {
        roomRepository.room = null;
        ChatException missingRoom = assertThrows(ChatException.class,
                () -> handler.handle(new GetOpsChatMessagesQuery(ROOM_ID, null, 30)));
        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, missingRoom.getErrorCode());

        roomRepository.room = room();
        ChatException outsideCursor = assertThrows(ChatException.class,
                () -> handler.handle(new GetOpsChatMessagesQuery(ROOM_ID, 99L, 30)));
        assertEquals(ChatErrorCode.MESSAGE_NOT_IN_ROOM, outsideCursor.getErrorCode());
    }

    private static ChatRoom room() {
        return ChatRoom.of(ROOM_ID, 1L, 10L, 101L, List.of(
                ChatParticipant.of(11L, ROOM_ID, 101L, ChatParticipantRole.REQUESTER, NOW, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, 202L, ChatParticipantRole.OWNER, null, NOW, NOW)), NOW, NOW);
    }

    private static ChatMessage message(Long id) {
        return ChatMessage.of(id, ROOM_ID, 202L, ChatMessageType.TEXT, new TextContent("message-" + id, false),
                "client-" + id, NOW.plusSeconds(id), NOW.plusSeconds(id));
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        @Override public ChatRoom save(ChatRoom chatRoom) { return chatRoom; }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(java.util.Collection<Long> postIds) { return List.of(); }
    }

    private static class FakeChatMessageRepository implements ChatMessageRepository {
        final List<ChatMessage> messages = new ArrayList<>();
        int requestedLimit;
        @Override public ChatMessage save(ChatMessage message) { messages.add(message); return message; }
        @Override public Optional<ChatMessage> findById(Long id) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId) { return Optional.empty(); }
        @Override public List<ChatMessage> findRecent(Long roomId, Long beforeMessageId, int limit) {
            requestedLimit = limit;
            long boundary = beforeMessageId == null ? Long.MAX_VALUE : beforeMessageId;
            return messages.stream().filter(message -> message.getChatRoomId().equals(roomId))
                    .filter(message -> message.getId() < boundary)
                    .sorted(Comparator.comparing(ChatMessage::getId).reversed()).limit(limit).toList();
        }
        @Override public List<ChatMessage> findAfter(Long roomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long id, Long roomId) {
            return messages.stream().anyMatch(message -> message.getId().equals(id) && message.getChatRoomId().equals(roomId));
        }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) { return 0; }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId, CardType cardType, Long targetId) { return Optional.empty(); }
    }
}
