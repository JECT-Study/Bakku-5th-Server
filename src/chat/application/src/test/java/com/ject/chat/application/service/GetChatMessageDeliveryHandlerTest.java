package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetChatMessageDeliveryQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GetChatMessageDeliveryHandlerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T11:00:00Z");
    private static final Long ROOM_ID = 5L;
    private static final Long SENDER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final GetChatMessageDeliveryHandler handler =
            new GetChatMessageDeliveryHandler(roomRepository, messageRepository);

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-6")
    @DisplayName("저장 메시지와 방에 남은 양쪽 참여자 ID를 발행 스냅샷으로 반환한다")
    void handle_returnsMessageAndCurrentParticipants() {
        roomRepository.room = room(null, null);
        messageRepository.message = message();

        ChatMessageDeliveryResult result = handler.handle(query(SENDER_ID));

        assertEquals(501L, result.message().messageId());
        assertEquals(List.of(SENDER_ID, COUNTERPART_ID), result.recipientMemberIds());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-4")
    @DisplayName("발신자가 방을 나갔거나 참여자가 아니면 CHAT_002다")
    void handle_leftOrNonParticipant_throwsChat002() {
        messageRepository.message = message();
        roomRepository.room = room(NOW, null);

        assertChat002(() -> handler.handle(query(SENDER_ID)));

        roomRepository.room = room(null, null);
        assertChat002(() -> handler.handle(query(303L)));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-6")
    @DisplayName("발행 대상에서는 이미 나간 상대를 제외한다")
    void handle_counterpartLeft_excludesCounterpart() {
        roomRepository.room = room(null, NOW);
        messageRepository.message = message();

        ChatMessageDeliveryResult result = handler.handle(query(SENDER_ID));

        assertEquals(List.of(SENDER_ID), result.recipientMemberIds());
    }

    private static GetChatMessageDeliveryQuery query(Long senderId) {
        return GetChatMessageDeliveryQuery.builder().messageId(501L).senderUserId(senderId).build();
    }

    private static ChatMessage message() {
        return ChatMessage.of(501L, ROOM_ID, SENDER_ID,
                com.ject.chat.domain.domain.message.ChatMessageType.TEXT,
                new TextContent("안녕하세요", false), "client-1", NOW, NOW);
    }

    private static ChatRoom room(Instant senderLeftAt, Instant counterpartLeftAt) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, SENDER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, SENDER_ID, ChatParticipantRole.REQUESTER,
                        senderLeftAt, true, null, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER,
                        counterpartLeftAt, true, null, NOW, NOW)), NOW, NOW);
    }

    private static void assertChat002(Runnable action) {
        ChatException exception = assertThrows(ChatException.class, action::run);
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, exception.getErrorCode());
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private ChatRoom room;
        @Override public ChatRoom save(ChatRoom chatRoom) { throw new AssertionError("조회는 저장하지 않는다"); }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.empty(); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }

    private static final class FakeChatMessageRepository implements ChatMessageRepository {
        private ChatMessage message;
        @Override public ChatMessage save(ChatMessage chatMessage) { throw new AssertionError("조회는 저장하지 않는다"); }
        @Override public Optional<ChatMessage> findById(Long id) { return Optional.ofNullable(message); }
        @Override public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId,
                                                                                    String clientMessageId) {
            return Optional.empty();
        }
        @Override public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) {
            return List.of();
        }
        @Override public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) { return List.of(); }
        @Override public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) { return false; }
        @Override public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) { return 0; }
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) { return Optional.empty(); }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId,
                com.ject.chat.domain.domain.message.CardType cardType, Long targetId) { return Optional.empty(); }
    }
}
