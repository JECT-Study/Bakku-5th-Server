package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageType;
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
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("204-chat-card-system-message-realtime-publish")
class GetServerChatMessageDeliveryHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");
    private static final Long ROOM_ID = 5L;
    private static final Long CURRENT_MEMBER_ID = 101L;
    private static final Long LEFT_MEMBER_ID = 202L;

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final GetServerChatMessageDeliveryHandler handler =
            new GetServerChatMessageDeliveryHandler(roomRepository, messageRepository);

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-6")
    @DisplayName("서버 메시지는 발신자 검증 없이 현재 참여자만 발행 대상으로 반환한다")
    void handle_returnsServerMessageAndCurrentParticipants() {
        roomRepository.room = room();
        messageRepository.message = cardMessage();

        ChatMessageDeliveryResult result = handler.handle(new GetServerChatMessageDeliveryQuery(501L));

        assertEquals(501L, result.message().messageId());
        assertNull(result.message().senderUserId());
        assertEquals(List.of(CURRENT_MEMBER_ID), result.recipientMemberIds());
    }

    private static ChatMessage cardMessage() {
        return ChatMessage.of(501L, ROOM_ID, null, ChatMessageType.CARD,
                new CardContent(CardType.APPOINTMENT_PROPOSAL, 31L), null, null,
                "appointment:31:proposed", NOW, NOW);
    }

    private static ChatRoom room() {
        return ChatRoom.of(ROOM_ID, 1L, 10L, CURRENT_MEMBER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, CURRENT_MEMBER_ID, ChatParticipantRole.REQUESTER,
                        null, true, null, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, LEFT_MEMBER_ID, ChatParticipantRole.OWNER,
                        NOW, true, null, NOW, NOW)), NOW, NOW);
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
        @Override public Optional<ChatMessage> findCard(Long chatRoomId, CardType cardType, Long targetId) {
            return Optional.empty();
        }
    }
}
