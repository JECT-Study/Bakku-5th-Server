package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomLinkStatus;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.repository.ChatRoomLockRepository;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
class ChatRoomCommandServiceTest {

    private static final Long EXCHANGE_ID = 1L;
    private static final Long POST_ID = 10L;
    private static final Long REQUESTER_ID = 100L;
    private static final Long OWNER_ID = 200L;
    private static final Long CHAT_ROOM_ID = 5L;
    private static final Long CARD_MESSAGE_ID = 20L;
    private static final Instant NOW = Instant.parse("2026-11-27T03:00:00Z");

    private FakeChatRoomRepository chatRoomRepository;
    private FakeChatRoomLockRepository lockRepository;
    private FakeChatMessageRepository chatMessageRepository;
    private List<Object> publishedEvents;
    private ChatRoomCommandService service;

    @BeforeEach
    void setUp() {
        chatRoomRepository = new FakeChatRoomRepository();
        lockRepository = new FakeChatRoomLockRepository();
        chatMessageRepository = new FakeChatMessageRepository();
        publishedEvents = new ArrayList<>();
        service = new ChatRoomCommandService(chatRoomRepository, lockRepository, chatMessageRepository,
                publishedEvents::add);
    }

    @Test
    @DisplayName("기존 방 조회 전에 게시글과 요청자 조합 잠금을 획득한다")
    void lockAndFind_locksBeforeReading() {
        chatRoomRepository.onFind = () -> assertEquals(List.of("lock"), lockRepository.events);

        ChatRoomLink link = service.lockAndFind(POST_ID, REQUESTER_ID);

        assertEquals(ChatRoomLinkStatus.ABSENT, link.status());
        assertEquals(List.of("lock"), lockRepository.events);
    }

    @Test
    @DisplayName("요청자가 남아 있는 기존 방이면 교환과 방 ID를 반환한다")
    void lockAndFind_activeRoom_returnsExistingIds() {
        chatRoomRepository.preload(activeRoom());

        ChatRoomLink link = service.lockAndFind(POST_ID, REQUESTER_ID);

        assertEquals(new ChatRoomLink(EXCHANGE_ID, CHAT_ROOM_ID, ChatRoomLinkStatus.ACTIVE), link);
    }

    @Test
    @DisplayName("요청자가 나간 기존 방이면 교환 ID와 나간 상태를 반환한다")
    void lockAndFind_leftRoom_returnsLeft() {
        chatRoomRepository.preload(leftRoom());

        ChatRoomLink link = service.lockAndFind(POST_ID, REQUESTER_ID);

        assertEquals(new ChatRoomLink(EXCHANGE_ID, null, ChatRoomLinkStatus.LEFT), link);
    }

    @Test
    @DisplayName("신규 채팅방을 만들면 요청자와 게시자를 함께 저장하고 방 ID를 반환한다")
    void create_savesRoomWithTwoParticipants() {
        Long chatRoomId = service.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID);

        assertEquals(CHAT_ROOM_ID, chatRoomId);
        ChatRoom saved = chatRoomRepository.findById(CHAT_ROOM_ID).orElseThrow();
        assertEquals(2, saved.getParticipants().size());
        assertEquals(List.of(REQUESTER_ID, OWNER_ID), saved.getParticipants().stream()
                .map(ChatParticipant::getMemberId).toList());
    }

    @Test
    @DisplayName("신규 채팅방은 교환 제품 카드로 시작하고 요청자만 그 카드까지 읽은 상태다")
    void create_savesExchangeCardAndInitialReadPositions() {
        Long chatRoomId = service.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID);

        assertEquals(CHAT_ROOM_ID, chatRoomId);
        assertEquals(1, chatMessageRepository.messages.size());
        ChatMessage cardMessage = chatMessageRepository.messages.get(0);
        assertEquals(CHAT_ROOM_ID, cardMessage.getChatRoomId());
        assertNull(cardMessage.getSenderUserId());
        assertNull(cardMessage.getClientMessageId());
        CardContent content = assertInstanceOf(CardContent.class, cardMessage.getContent());
        assertEquals(CardType.EXCHANGE_ITEMS, content.cardType());
        assertEquals(EXCHANGE_ID, content.targetId());
        assertEquals("exchange:1:room:5:exchange-items-card-created", cardMessage.getServerEventKey());
        assertEquals(List.of(new ChatMessageChanged(CARD_MESSAGE_ID, ChatMessageChangeType.CREATED)),
                publishedEvents);

        ChatRoom saved = chatRoomRepository.findById(CHAT_ROOM_ID).orElseThrow();
        assertEquals(CARD_MESSAGE_ID, saved.currentParticipantOf(REQUESTER_ID).getLastReadMessageId());
        assertNull(saved.currentParticipantOf(OWNER_ID).getLastReadMessageId());
        assertEquals(0, chatMessageRepository.countUnreadMessages(CHAT_ROOM_ID, REQUESTER_ID,
                saved.currentParticipantOf(REQUESTER_ID).getLastReadMessageId()));
        assertEquals(1, chatMessageRepository.countUnreadMessages(CHAT_ROOM_ID, OWNER_ID,
                saved.currentParticipantOf(OWNER_ID).getLastReadMessageId()));
    }

    @Test
    @DisplayName("최초 카드 저장 실패는 성공으로 삼키지 않고 읽음 위치를 저장하지 않는다")
    void create_cardSaveFailure_propagatesWithoutReadPositionSave() {
        IllegalStateException failure = new IllegalStateException("카드 저장 실패");
        chatMessageRepository.saveFailure = failure;

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> service.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID));

        assertSame(failure, thrown);
        assertEquals(1, chatRoomRepository.saveCount);
        ChatRoom saved = chatRoomRepository.findById(CHAT_ROOM_ID).orElseThrow();
        assertNull(saved.currentParticipantOf(REQUESTER_ID).getLastReadMessageId());
        assertNull(saved.currentParticipantOf(OWNER_ID).getLastReadMessageId());
        assertTrue(publishedEvents.isEmpty());
    }

    @Test
    @DisplayName("요청자 읽음 위치 저장 실패는 성공으로 삼키지 않는다")
    void create_readPositionSaveFailure_propagates() {
        IllegalStateException failure = new IllegalStateException("읽음 위치 저장 실패");
        chatRoomRepository.secondSaveFailure = failure;

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> service.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID));

        assertSame(failure, thrown);
        assertEquals(1, chatMessageRepository.messages.size());
        assertEquals(2, chatRoomRepository.saveCount);
    }

    private static ChatRoom activeRoom() {
        return restoredRoom(null);
    }

    private static ChatRoom leftRoom() {
        return restoredRoom(NOW);
    }

    private static ChatRoom restoredRoom(Instant requesterLeftAt) {
        return ChatRoom.of(CHAT_ROOM_ID, EXCHANGE_ID, POST_ID, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, CHAT_ROOM_ID, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        requesterLeftAt, NOW, NOW),
                ChatParticipant.of(12L, CHAT_ROOM_ID, OWNER_ID, ChatParticipantRole.OWNER,
                        null, NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomLockRepository implements ChatRoomLockRepository {
        private final List<String> events = new java.util.ArrayList<>();

        @Override
        public void lock(Long postId, Long requesterId) {
            assertEquals(POST_ID, postId);
            assertEquals(REQUESTER_ID, requesterId);
            events.add("lock");
        }
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        private final Map<Long, ChatRoom> store = new HashMap<>();
        private Runnable onFind = () -> { };
        private int saveCount;
        private RuntimeException secondSaveFailure;

        @Override
        public ChatRoom save(ChatRoom chatRoom) {
            saveCount++;
            if (saveCount == 2 && secondSaveFailure != null) {
                throw secondSaveFailure;
            }
            ChatRoom saved = ChatRoom.of(CHAT_ROOM_ID, chatRoom.getExchangeId(), chatRoom.getPostId(),
                    chatRoom.getRequesterId(), chatRoom.getParticipants().stream()
                            .map(participant -> ChatParticipant.of(
                                    participant.getRole() == ChatParticipantRole.REQUESTER ? 11L : 12L,
                                    CHAT_ROOM_ID,
                                    participant.getMemberId(),
                                    participant.getRole(),
                                    participant.getLeftAt(),
                                    participant.isNotificationEnabled(),
                                    participant.getLastReadMessageId(),
                                    NOW,
                                    NOW))
                            .toList(), NOW, NOW);
            store.put(CHAT_ROOM_ID, saved);
            return saved;
        }

        @Override
        public Optional<ChatRoom> findById(Long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<ChatRoom> findByIdForUpdate(Long id) {
            return findById(id);
        }

        @Override
        public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            onFind.run();
            return store.values().stream()
                    .filter(room -> room.getPostId().equals(postId) && room.getRequesterId().equals(requesterId))
                    .findFirst();
        }

        @Override
        public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
            return store.values().stream().filter(room -> room.getExchangeId().equals(exchangeId))
                    .map(ChatRoom::getId).findFirst();
        }

        @Override
        public int countActiveRequestsByPostId(Long postId) {
            return (int) store.values().stream()
                    .filter(room -> room.getPostId().equals(postId) && room.isActiveForRequester()).count();
        }

        @Override
        public List<ChatRoom> findAllByPostIdIn(java.util.Collection<Long> postIds) {
            return store.values().stream().filter(room -> postIds.contains(room.getPostId())).toList();
        }

        void preload(ChatRoom chatRoom) {
            store.put(chatRoom.getId(), chatRoom);
        }
    }

    private static class FakeChatMessageRepository implements ChatMessageRepository {
        private final List<ChatMessage> messages = new ArrayList<>();
        private RuntimeException saveFailure;

        @Override
        public ChatMessage save(ChatMessage chatMessage) {
            if (saveFailure != null) {
                throw saveFailure;
            }
            ChatMessage saved = ChatMessage.of(CARD_MESSAGE_ID, chatMessage.getChatRoomId(),
                    chatMessage.getSenderUserId(), chatMessage.getType(), chatMessage.getContent(),
                    chatMessage.getClientMessageId(), chatMessage.getRequestFingerprint(),
                    chatMessage.getServerEventKey(), NOW, NOW);
            messages.add(saved);
            return saved;
        }

        @Override
        public Optional<ChatMessage> findById(Long id) {
            return messages.stream().filter(message -> message.getId().equals(id)).findFirst();
        }

        @Override
        public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId) {
            return Optional.empty();
        }

        @Override
        public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) {
            return messages.stream().filter(message -> message.getChatRoomId().equals(chatRoomId)).limit(limit).toList();
        }

        @Override
        public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) {
            return messages.stream()
                    .filter(message -> message.getChatRoomId().equals(chatRoomId) && message.getId() > afterMessageId)
                    .toList();
        }

        @Override
        public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) {
            return messages.stream().anyMatch(message -> message.getId().equals(messageId)
                    && message.getChatRoomId().equals(chatRoomId));
        }

        @Override
        public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) {
            return (int) messages.stream()
                    .filter(message -> message.getChatRoomId().equals(chatRoomId))
                    .filter(message -> lastReadMessageId == null || message.getId() > lastReadMessageId)
                    .filter(message -> message.getSenderUserId() == null || !message.getSenderUserId().equals(memberId))
                    .count();
        }

        @Override
        public Optional<ChatMessage> findByServerEventKey(String serverEventKey) {
            return messages.stream().filter(message -> serverEventKey.equals(message.getServerEventKey())).findFirst();
        }

        @Override
        public Optional<ChatMessage> findCard(Long chatRoomId,
                                              com.ject.chat.domain.domain.message.CardType cardType,
                                              Long targetId) {
            return messages.stream()
                    .filter(message -> message.getChatRoomId().equals(chatRoomId))
                    .filter(message -> message.getContent() instanceof CardContent card
                            && card.cardType() == cardType && card.targetId().equals(targetId))
                    .findFirst();
        }
    }
}
