package com.ject.chat.application.service;

import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRoomParticipantLookupServiceTest {

    private static final Long CHAT_ROOM_ID = 10L;
    private static final Long CURRENT_MEMBER_ID = 100L;
    private static final Long LEFT_MEMBER_ID = 200L;
    private static final Long NON_PARTICIPANT_MEMBER_ID = 300L;
    private static final Instant LEFT_AT = Instant.parse("2026-12-05T00:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-05T01:00:00Z");

    @Test
    @DisplayName("현재 참여자는 true를 받고 채팅방을 한 번만 조회한다")
    void isCurrentParticipant_currentParticipant_returnsTrue() {
        // given
        FakeChatRoomRepository repository = new FakeChatRoomRepository(room());
        ChatRoomParticipantLookupService service = new ChatRoomParticipantLookupService(repository);

        // when
        boolean currentParticipant = service.isCurrentParticipant(CHAT_ROOM_ID, CURRENT_MEMBER_ID);

        // then
        assertTrue(currentParticipant);
        assertEquals(1, repository.findByIdCalls);
        assertEquals(CHAT_ROOM_ID, repository.lastChatRoomId);
    }

    @Test
    @DisplayName("존재하지 않는 채팅방은 false를 반환한다")
    void isCurrentParticipant_missingChatRoom_returnsFalse() {
        // given
        FakeChatRoomRepository repository = new FakeChatRoomRepository(null);
        ChatRoomParticipantLookupService service = new ChatRoomParticipantLookupService(repository);

        // when
        boolean currentParticipant = service.isCurrentParticipant(CHAT_ROOM_ID, CURRENT_MEMBER_ID);

        // then
        assertFalse(currentParticipant);
        assertEquals(1, repository.findByIdCalls);
    }

    @Test
    @DisplayName("참여 이력이 없는 회원은 false를 반환한다")
    void isCurrentParticipant_nonParticipant_returnsFalse() {
        // given
        ChatRoomParticipantLookupService service = new ChatRoomParticipantLookupService(
                new FakeChatRoomRepository(room()));

        // when
        boolean currentParticipant = service.isCurrentParticipant(CHAT_ROOM_ID, NON_PARTICIPANT_MEMBER_ID);

        // then
        assertFalse(currentParticipant);
    }

    @Test
    @DisplayName("채팅방에서 나간 회원은 false를 반환한다")
    void isCurrentParticipant_leftParticipant_returnsFalse() {
        // given
        ChatRoomParticipantLookupService service = new ChatRoomParticipantLookupService(
                new FakeChatRoomRepository(room()));

        // when
        boolean currentParticipant = service.isCurrentParticipant(CHAT_ROOM_ID, LEFT_MEMBER_ID);

        // then
        assertFalse(currentParticipant);
    }

    private static ChatRoom room() {
        return ChatRoom.of(CHAT_ROOM_ID, 20L, 30L, CURRENT_MEMBER_ID, List.of(
                ChatParticipant.of(1L, CHAT_ROOM_ID, CURRENT_MEMBER_ID, ChatParticipantRole.REQUESTER, null,
                        NOW, NOW),
                ChatParticipant.of(2L, CHAT_ROOM_ID, LEFT_MEMBER_ID, ChatParticipantRole.OWNER, LEFT_AT,
                        NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {

        private final ChatRoom chatRoom;
        private int findByIdCalls;
        private Long lastChatRoomId;

        private FakeChatRoomRepository(ChatRoom chatRoom) {
            this.chatRoom = chatRoom;
        }

        @Override
        public ChatRoom save(ChatRoom chatRoom) {
            return chatRoom;
        }

        @Override
        public Optional<ChatRoom> findById(Long chatRoomId) {
            findByIdCalls++;
            lastChatRoomId = chatRoomId;
            if (chatRoom == null || !chatRoom.getId().equals(chatRoomId)) {
                return Optional.empty();
            }
            return Optional.of(chatRoom);
        }

        @Override
        public Optional<ChatRoom> findByIdForUpdate(Long chatRoomId) {
            return findById(chatRoomId);
        }

        @Override
        public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }

        @Override
        public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
            return Optional.empty();
        }

        @Override
        public int countActiveRequestsByPostId(Long postId) {
            return 0;
        }

        @Override
        public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) {
            return List.of();
        }
    }
}
