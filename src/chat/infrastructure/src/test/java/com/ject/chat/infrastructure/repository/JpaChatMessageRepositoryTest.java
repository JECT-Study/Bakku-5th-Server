package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.port.ChatMessageSaveConflictException;
import com.ject.chat.application.service.ChatRoomCommandService;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ImageContent;
import com.ject.chat.domain.domain.message.PlaceContent;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.SystemLinkType;
import com.ject.chat.domain.domain.message.SystemMessageCode;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.infrastructure.ChatPostgresTest;
import com.ject.common.jpa.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
@Import({JpaChatRoomRepository.class, JpaChatMessageRepository.class, JpaAuditingConfig.class})
class JpaChatMessageRepositoryTest extends ChatPostgresTest {

    @Autowired private JpaChatRoomRepository roomRepository;
    @Autowired private JpaChatMessageRepository messageRepository;
    @Autowired private EntityManager entityManager;
    private Long roomId;

    @BeforeEach
    void setUp() {
        roomId = roomRepository.save(ChatRoom.create(1000L, 2000L, 3000L, 4000L)).getId();
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-5")
    @DisplayName("TEXT IMAGE PLACE SYSTEM CARD를 저장하고 타입별 내용을 복원한다")
    void save_roundTripsAllMessageTypes() {
        ChatMessage text = messageRepository.save(ChatMessage.createText(roomId, 3000L, "client-text",
                new TextContent("안녕하세요", false)));
        ChatMessage image = messageRepository.save(ChatMessage.createImage(roomId, 3000L, "client-image",
                new ImageContent(List.of("https://cdn/a", "https://cdn/b"))));
        ChatMessage place = messageRepository.save(ChatMessage.createPlace(roomId, 3000L, "client-place",
                new PlaceContent("홍대입구역", "서울 마포구", 37.5571, 126.9245)));
        ChatMessage system = messageRepository.save(ChatMessage.createSystem(roomId,
                new SystemContent(SystemMessageCode.ATTACHED_POST_UPDATED, "수정했어요", SystemLinkType.POST, 20L)));
        ChatMessage card = messageRepository.save(ChatMessage.createCard(roomId,
                new CardContent(CardType.APPOINTMENT_PROPOSAL, 30L)));
        entityManager.flush();
        entityManager.clear();

        List<ChatMessage> restored = messageRepository.findRecent(roomId, null, 10);

        assertEquals(List.of(card.getId(), system.getId(), place.getId(), image.getId(), text.getId()),
                restored.stream().map(ChatMessage::getId).toList());
        PlaceContent placeContent = assertInstanceOf(PlaceContent.class, restored.get(2).getContent());
        assertEquals("홍대입구역", placeContent.name());
        assertEquals("서울 마포구", placeContent.address());
        assertEquals(37.5571, placeContent.latitude());
        assertEquals(126.9245, placeContent.longitude());
        ImageContent imageContent = assertInstanceOf(ImageContent.class, restored.get(3).getContent());
        assertEquals(List.of("https://cdn/a", "https://cdn/b"), imageContent.imageUrls());
        assertEquals(place.getRequestFingerprint(), restored.get(2).getRequestFingerprint());
        assertEquals(image.getRequestFingerprint(), restored.get(3).getRequestFingerprint());
        assertEquals(text.getRequestFingerprint(), restored.get(4).getRequestFingerprint());
    }

    @Test
    @DisplayName("recent는 cursor 이전을 내림차순, after는 이후를 오름차순 조회한다")
    void queries_useExclusiveIdBoundariesAndExpectedOrder() {
        ChatMessage first = messageRepository.save(ChatMessage.createText(roomId, 3000L, "first",
                new TextContent("첫째", false)));
        ChatMessage second = messageRepository.save(ChatMessage.createText(roomId, 3000L, "second",
                new TextContent("둘째", false)));
        ChatMessage third = messageRepository.save(ChatMessage.createText(roomId, 3000L, "third",
                new TextContent("셋째", false)));
        entityManager.flush();
        entityManager.clear();

        assertEquals(List.of(second.getId(), first.getId()), messageRepository.findRecent(roomId, third.getId(), 10)
                .stream().map(ChatMessage::getId).toList());
        assertEquals(List.of(second.getId(), third.getId()), messageRepository.findAfter(roomId, first.getId())
                .stream().map(ChatMessage::getId).toList());
    }

    @Test
    @DisplayName("sender와 clientMessageId 조합은 유일하고 다른 sender의 같은 UUID는 허용한다")
    void save_enforcesSenderClientMessageUniqueScope() {
        String clientMessageId = "01933f5e-7b2a-7000-8000-000000000001";
        ChatMessage first = messageRepository.save(ChatMessage.createText(roomId, 3000L, clientMessageId,
                new TextContent("첫 메시지", false)));
        entityManager.flush();

        assertEquals(first.getId(), messageRepository.findBySenderUserIdAndClientMessageId(3000L, clientMessageId)
                .orElseThrow().getId());
        assertEquals(first.getId(), messageRepository.findById(first.getId()).orElseThrow().getId());

        messageRepository.save(ChatMessage.createText(roomId, 4000L, clientMessageId,
                new TextContent("다른 발신자", false)));
        entityManager.flush();

        ChatMessageSaveConflictException exception = assertThrows(ChatMessageSaveConflictException.class, () -> {
            messageRepository.save(ChatMessage.createText(roomId, 3000L, clientMessageId,
                    new TextContent("중복", false)));
            entityManager.flush();
        });
        assertInstanceOf(DataIntegrityViolationException.class, exception.getCause());
    }

    @Test
    @Tag("175-chat-message-read")
    @Tag("AC:175-chat-message-read:AC-4")
    @DisplayName("안 읽은 수는 저장 위치 이후의 상대와 서버 메시지만 해당 방에서 집계한다")
    void countUnreadMessages_countsCounterpartAndServerMessagesOnlyAfterStoredPosition() {
        ChatMessage readPosition = messageRepository.save(ChatMessage.createText(roomId, 4000L, "read-position",
                new TextContent("여기까지 읽음", false)));
        messageRepository.save(ChatMessage.createText(roomId, 4000L, "counterpart-text",
                new TextContent("상대 메시지", false)));
        messageRepository.save(ChatMessage.createImage(roomId, 4000L, "counterpart-image",
                new ImageContent(List.of("chat/5/a.jpg"))));
        messageRepository.save(ChatMessage.createText(roomId, 3000L, "my-text",
                new TextContent("내 메시지", false)));
        messageRepository.save(ChatMessage.createSystem(roomId,
                new SystemContent(SystemMessageCode.ATTACHED_POST_UPDATED, "수정했어요", null, null)));
        ChatMessage latest = messageRepository.save(ChatMessage.createCard(roomId,
                new CardContent(CardType.APPOINTMENT_PROPOSAL, 30L)));

        Long otherRoomId = roomRepository.save(ChatRoom.create(1001L, 2001L, 3001L, 4001L)).getId();
        messageRepository.save(ChatMessage.createText(otherRoomId, 4001L, "other-room",
                new TextContent("다른 방 메시지", false)));
        entityManager.flush();
        entityManager.clear();

        assertEquals(4, messageRepository.countUnreadMessages(roomId, 3000L, readPosition.getId()));
        assertEquals(0, messageRepository.countUnreadMessages(roomId, 3000L, latest.getId()));
    }

    @Test
    @DisplayName("교환 요청 채팅방은 최초 제품 카드를 저장하고 요청자와 게시자의 읽음 상태를 다르게 시작한다")
    void createExchangeRequestRoom_persistsInitialCardAndParticipantReadPositions() {
        ChatRoomCommandService service = new ChatRoomCommandService(roomRepository, (postId, requesterId) -> { },
                messageRepository, event -> { });

        Long createdRoomId = service.create(5000L, 6000L, 7000L, 8000L);
        entityManager.flush();
        entityManager.clear();

        ChatRoom restoredRoom = roomRepository.findById(createdRoomId).orElseThrow();
        ChatMessage cardMessage = messageRepository.findRecent(createdRoomId, null, 10).get(0);
        CardContent cardContent = assertInstanceOf(CardContent.class, cardMessage.getContent());
        assertEquals(CardType.EXCHANGE_ITEMS, cardContent.cardType());
        assertEquals(5000L, cardContent.targetId());
        assertNull(cardMessage.getSenderUserId());

        Long requesterReadPosition = restoredRoom.getParticipants().stream()
                .filter(participant -> participant.getRole() == ChatParticipantRole.REQUESTER)
                .findFirst().orElseThrow().getLastReadMessageId();
        Long ownerReadPosition = restoredRoom.getParticipants().stream()
                .filter(participant -> participant.getRole() == ChatParticipantRole.OWNER)
                .findFirst().orElseThrow().getLastReadMessageId();
        assertEquals(cardMessage.getId(), requesterReadPosition);
        assertNull(ownerReadPosition);
        assertEquals(0, messageRepository.countUnreadMessages(createdRoomId, 7000L, requesterReadPosition));
        assertEquals(1, messageRepository.countUnreadMessages(createdRoomId, 8000L, ownerReadPosition));
    }

    @Test
    @Tag("204-chat-card-system-message-realtime-publish")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-2")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-4")
    @DisplayName("server event key는 저장 후 복원되고 전체 메시지에서 유일하다")
    void serverEventKey_roundTripsAndIsUnique() {
        String eventKey = "appointment:30:proposed:room:" + roomId + ":card-created";
        ChatMessage saved = messageRepository.save(ChatMessage.createCard(roomId,
                new CardContent(CardType.APPOINTMENT_PROPOSAL, 30L), eventKey));
        entityManager.flush();
        entityManager.clear();

        assertEquals(saved.getId(), messageRepository.findByServerEventKey(eventKey).orElseThrow().getId());
        assertEquals(eventKey, messageRepository.findById(saved.getId()).orElseThrow().getServerEventKey());

        assertThrows(DataIntegrityViolationException.class, () -> {
            messageRepository.save(ChatMessage.createSystem(roomId,
                    new SystemContent(SystemMessageCode.APPOINTMENT_CANCELED, "약속이 취소됐어요", null, null),
                    eventKey));
            entityManager.flush();
        });
    }

    @Test
    @Tag("204-chat-card-system-message-realtime-publish")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-3")
    @DisplayName("카드 자연키로 조회하고 terminal 전이 저장 시 같은 행과 생성 시각을 보존한다")
    void cardTransition_updatesExistingRowAndPreservesCreatedAt() {
        ChatMessage saved = messageRepository.save(ChatMessage.createCard(roomId,
                new CardContent(CardType.APPOINTMENT_PROPOSAL, 30L), "appointment:30:proposed"));
        entityManager.flush();
        entityManager.clear();
        ChatMessage original = messageRepository.findCard(roomId, CardType.APPOINTMENT_PROPOSAL, 30L)
                .orElseThrow();
        Instant transitionAt = original.getUpdatedAt().plusSeconds(60);

        ChatMessage updated = messageRepository.save(original.updateCardTransition(
                "appointment:30:confirmed:proposal-updated", transitionAt));
        entityManager.flush();
        entityManager.clear();

        ChatMessage restored = messageRepository.findCard(roomId, CardType.APPOINTMENT_PROPOSAL, 30L)
                .orElseThrow();
        assertEquals(saved.getId(), updated.getId());
        assertEquals(saved.getId(), restored.getId());
        assertEquals(original.getCreatedAt(), restored.getCreatedAt());
        assertEquals("appointment:30:confirmed:proposal-updated", restored.getServerEventKey());
        assertEquals(1, messageRepository.findRecent(roomId, null, 10).size());
    }
}
