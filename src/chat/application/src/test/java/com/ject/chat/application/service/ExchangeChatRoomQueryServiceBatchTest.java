package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomLinkStatus;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("exchange-chat-room-links-batch")
class ExchangeChatRoomQueryServiceBatchTest {

    private static final Long MEMBER_ID = 100L;
    private static final Long OTHER_MEMBER_ID = 200L;
    private static final Instant NOW = Instant.parse("2026-12-05T00:00:00Z");

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-1")
    @Tag("AC:exchange-chat-room-links-batch:AC-2")
    @DisplayName("대상 회원의 채팅방 참여 상태를 ACTIVE 또는 LEFT 링크로 반환한다")
    void findChatRoomLinksByExchangeIds_returnsMemberSpecificLinks() {
        FakeChatRoomRepository repository = new FakeChatRoomRepository();
        repository.add(room(1L, 11L, null, null));
        repository.add(room(2L, 22L, NOW, null));
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(repository);

        Map<Long, ChatRoomLink> links = service.findChatRoomLinksByExchangeIds(List.of(1L, 2L), MEMBER_ID);

        assertEquals(new ChatRoomLink(1L, 11L, ChatRoomLinkStatus.ACTIVE), links.get(1L));
        assertEquals(new ChatRoomLink(2L, null, ChatRoomLinkStatus.LEFT), links.get(2L));
        assertEquals(1, repository.batchReadCount);
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-3")
    @DisplayName("빈 교환 ID 목록은 저장소를 호출하지 않고 빈 링크 Map을 반환한다")
    void findChatRoomLinksByExchangeIds_emptyInput_returnsEmptyWithoutRepositoryRead() {
        FakeChatRoomRepository repository = new FakeChatRoomRepository();
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(repository);

        Map<Long, ChatRoomLink> links = service.findChatRoomLinksByExchangeIds(List.of(), MEMBER_ID);

        assertEquals(Map.of(), links);
        assertEquals(0, repository.batchReadCount);
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-3")
    @DisplayName("중복 교환 ID는 한 번만 조회하고 한 개의 링크만 반환한다")
    void findChatRoomLinksByExchangeIds_duplicateInput_readsAndReturnsOnce() {
        FakeChatRoomRepository repository = new FakeChatRoomRepository();
        repository.add(room(1L, 11L, null, null));
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(repository);

        Map<Long, ChatRoomLink> links = service.findChatRoomLinksByExchangeIds(List.of(1L, 1L, 1L), MEMBER_ID);

        assertEquals(Map.of(1L, new ChatRoomLink(1L, 11L, ChatRoomLinkStatus.ACTIVE)), links);
        assertEquals(List.of(1L), repository.lastExchangeIds);
        assertEquals(MEMBER_ID, repository.lastMemberId);
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-4")
    @DisplayName("방이 없거나 대상 회원이 참여하지 않은 교환은 링크에서 제외한다")
    void findChatRoomLinksByExchangeIds_missingRoomOrParticipant_excludesExchange() {
        FakeChatRoomRepository repository = new FakeChatRoomRepository();
        repository.add(roomWithOnlyParticipant(2L, 22L, null, OTHER_MEMBER_ID));
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(repository);

        Map<Long, ChatRoomLink> links = service.findChatRoomLinksByExchangeIds(List.of(1L, 2L), MEMBER_ID);

        assertFalse(links.containsKey(1L));
        assertFalse(links.containsKey(2L));
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-4")
    @DisplayName("상대 회원의 나가기 상태는 대상 회원의 ACTIVE 링크에 영향을 주지 않는다")
    void findChatRoomLinksByExchangeIds_otherMemberLeft_keepsTargetMemberActive() {
        FakeChatRoomRepository repository = new FakeChatRoomRepository();
        repository.add(room(1L, 11L, null, NOW));
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(repository);

        ChatRoomLink link = service.findChatRoomLinksByExchangeIds(List.of(1L), MEMBER_ID).get(1L);

        assertEquals(ChatRoomLinkStatus.ACTIVE, link.status());
        assertEquals(11L, link.chatRoomId());
        assertEquals(1L, link.exchangeId());
    }

    private static ChatRoom room(Long exchangeId, Long chatRoomId, Instant memberLeftAt, Instant otherMemberLeftAt) {
        return ChatRoom.of(chatRoomId, exchangeId, 10L, MEMBER_ID, List.of(
                ChatParticipant.of(chatRoomId * 10, chatRoomId, MEMBER_ID, ChatParticipantRole.REQUESTER,
                        memberLeftAt, NOW, NOW),
                ChatParticipant.of(chatRoomId * 10 + 1, chatRoomId, OTHER_MEMBER_ID, ChatParticipantRole.OWNER,
                        otherMemberLeftAt, NOW, NOW)), NOW, NOW);
    }

    private static ChatRoom roomWithOnlyParticipant(Long exchangeId, Long chatRoomId, Instant memberLeftAt,
                                                    Long onlyMemberId) {
        if (onlyMemberId == null) {
            return room(exchangeId, chatRoomId, memberLeftAt, null);
        }
        return ChatRoom.of(chatRoomId, exchangeId, 10L, onlyMemberId, List.of(
                ChatParticipant.of(chatRoomId * 10, chatRoomId, onlyMemberId, ChatParticipantRole.REQUESTER,
                        memberLeftAt, NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {

        private final Map<Long, ChatRoom> roomsByExchangeId = new HashMap<>();
        private int batchReadCount;
        private List<Long> lastExchangeIds = List.of();
        private Long lastMemberId;

        @Override
        public ChatRoom save(ChatRoom chatRoom) {
            return chatRoom;
        }

        @Override
        public Optional<ChatRoom> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public Optional<ChatRoom> findByIdForUpdate(Long id) {
            return Optional.empty();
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

        @Override
        public Map<Long, ChatRoom> findAllByExchangeIdIn(Collection<Long> exchangeIds, Long memberId) {
            batchReadCount++;
            lastExchangeIds = exchangeIds.stream().distinct().toList();
            lastMemberId = memberId;
            Map<Long, ChatRoom> foundRooms = new HashMap<>();
            for (Long exchangeId : lastExchangeIds) {
                ChatRoom chatRoom = roomsByExchangeId.get(exchangeId);
                if (chatRoom != null) {
                    foundRooms.put(exchangeId, chatRoom);
                }
            }
            return foundRooms;
        }

        private void add(ChatRoom chatRoom) {
            roomsByExchangeId.put(chatRoom.getExchangeId(), chatRoom);
        }
    }
}
