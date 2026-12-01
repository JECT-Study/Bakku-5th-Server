package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.TextMessageContentResult;
import com.ject.chat.application.dto.query.GetChatMessageQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageType;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
class GetChatMessageHandlerTest {

    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");
    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final GetChatMessageHandler handler = new GetChatMessageHandler(roomRepository, messageRepository);

    @Test
    @DisplayName("저장된 메시지 한 건을 기존 ChatMessageResult 계약으로 조회한다")
    void get_savedMessage_returnsExistingResultContract() {
        roomRepository.room = room();
        messageRepository.message = message();

        ChatMessageResult result = handler.handle(new GetChatMessageQuery(501L, 101L));

        assertEquals(501L, result.messageId());
        assertEquals(5L, result.chatRoomId());
        assertEquals(101L, result.senderUserId());
        assertEquals("01933f5e-7b2a-7000-8000-000000000001", result.clientMessageId());
        assertEquals("안녕하세요", assertInstanceOf(TextMessageContentResult.class, result.content()).text());
    }

    @Test
    @DisplayName("메시지가 없거나 조회자가 현재 참여자가 아니면 존재를 노출하지 않는다")
    void get_missingOrUnauthorizedMessage_throwsChatError() {
        roomRepository.room = room();

        ChatException missing = assertThrows(ChatException.class,
                () -> handler.handle(new GetChatMessageQuery(999L, 101L)));
        assertEquals(ChatErrorCode.MESSAGE_NOT_IN_ROOM, missing.getErrorCode());

        messageRepository.message = message();
        ChatException unauthorized = assertThrows(ChatException.class,
                () -> handler.handle(new GetChatMessageQuery(501L, 303L)));
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, unauthorized.getErrorCode());
    }

    private static ChatRoom room() {
        return ChatRoom.of(5L, 1L, 10L, 101L, List.of(
                ChatParticipant.of(11L, 5L, 101L, ChatParticipantRole.REQUESTER, null, NOW, NOW),
                ChatParticipant.of(12L, 5L, 202L, ChatParticipantRole.OWNER, null, NOW, NOW)), NOW, NOW);
    }

    private static ChatMessage message() {
        return ChatMessage.of(501L, 5L, 101L, ChatMessageType.TEXT,
                new TextContent("안녕하세요", false), "01933f5e-7b2a-7000-8000-000000000001", NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        @Override public ChatRoom save(ChatRoom chatRoom) { room = chatRoom; return chatRoom; }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return findById(id); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(java.util.Collection<Long> postIds) { return List.of(); }
    }

    private static class FakeChatMessageRepository implements ChatMessageRepository {
        ChatMessage message;
        @Override public ChatMessage save(ChatMessage chatMessage) { message = chatMessage; return chatMessage; }
        @Override public Optional<ChatMessage> findById(Long id) {
            return Optional.ofNullable(message).filter(found -> found.getId().equals(id));
        }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId,
                                                                                    String clientMessageId) {
            return Optional.empty();
        }
        @Override public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) { return List.of(); }
        @Override public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) { return false; }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) { return 0; }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId,
                com.ject.chat.domain.domain.message.CardType cardType, Long targetId) { return Optional.empty(); }
    }
}
