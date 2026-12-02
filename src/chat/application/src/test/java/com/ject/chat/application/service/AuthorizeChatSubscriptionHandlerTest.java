package com.ject.chat.application.service;

import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthorizeChatSubscriptionHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long MEMBER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");

    private final FakeChatRoomRepository repository = new FakeChatRoomRepository();
    private AuthorizeChatSubscriptionHandler handler;

    @BeforeEach
    void setUp() {
        repository.room = room(null);
        handler = new AuthorizeChatSubscriptionHandler(repository);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-6")
    @DisplayName("현재 참여자는 채팅방을 한 번 조회하고 저장 없이 구독 권한을 얻는다")
    void authorize_activeParticipant_succeedsWithoutSave() {
        handler.authorize(MEMBER_ID, ROOM_ID);

        assertEquals(ROOM_ID, repository.requestedRoomId);
        assertEquals(1, repository.findCount);
        assertEquals(0, repository.saveCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-8")
    @DisplayName("채팅방이 없으면 CHAT_001이고 저장하지 않는다")
    void authorize_missingRoom_throwsChat001() {
        repository.room = null;

        ChatException exception = assertThrows(ChatException.class,
                () -> handler.authorize(MEMBER_ID, ROOM_ID));

        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, exception.getErrorCode());
        assertEquals(0, repository.saveCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-7")
    @DisplayName("비참여자와 이미 퇴장한 참여자는 모두 CHAT_002다")
    void authorize_nonParticipantOrLeft_throwsChat002() {
        ChatException nonParticipant = assertThrows(ChatException.class,
                () -> handler.authorize(999L, ROOM_ID));
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, nonParticipant.getErrorCode());

        repository.room = room(NOW);
        ChatException left = assertThrows(ChatException.class,
                () -> handler.authorize(MEMBER_ID, ROOM_ID));
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, left.getErrorCode());
        assertEquals(0, repository.saveCount);
    }

    private static ChatRoom room(Instant memberLeftAt) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, MEMBER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, MEMBER_ID, ChatParticipantRole.REQUESTER,
                        memberLeftAt, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER,
                        null, NOW, NOW)), NOW, NOW);
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private ChatRoom room;
        private Long requestedRoomId;
        private int findCount;
        private int saveCount;

        @Override
        public ChatRoom save(ChatRoom chatRoom) {
            saveCount++;
            room = chatRoom;
            return chatRoom;
        }

        @Override
        public Optional<ChatRoom> findById(Long id) {
            requestedRoomId = id;
            findCount++;
            return Optional.ofNullable(room);
        }

        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.empty(); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }
}
