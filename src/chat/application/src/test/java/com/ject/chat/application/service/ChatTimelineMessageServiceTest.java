package com.ject.chat.application.service;

import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.application.dto.ChatAppointmentExchange;
import com.ject.chat.application.port.ChatTimelineExchangePort;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageType;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.SystemMessageCode;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.AppointmentConfirmed;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.AppointmentProposed;
import com.ject.common.event.post.PostUpdated;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("204-chat-card-system-message-realtime-publish")
class ChatTimelineMessageServiceTest {

    private static final Long APPOINTMENT_ID = 31L;
    private static final Long EXCHANGE_ID = 41L;
    private static final Long ROOM_ID = 51L;
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-01T01:00:00Z");

    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private final FakeChatMessageRepository messageRepository = new FakeChatMessageRepository();
    private final FakeChatTimelineExchangePort exchangePort = new FakeChatTimelineExchangePort();
    private final List<Object> publishedEvents = new ArrayList<>();
    private final ApplicationEventPublisher eventPublisher = publishedEvents::add;
    private ChatTimelineMessageService service;

    @BeforeEach
    void setUp() {
        roomRepository.exchangeRoomIds.put(EXCHANGE_ID, ROOM_ID);
        service = new ChatTimelineMessageService(roomRepository, messageRepository, exchangePort, eventPublisher);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-1")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-2")
    @DisplayName("약속 제안은 해당 교환 방에 APPOINTMENT_PROPOSAL 카드를 저장하고 CREATED를 발행한다")
    void createAppointmentProposal_savesCardAndPublishesCreated() {
        service.createAppointmentProposal(new AppointmentProposed(APPOINTMENT_ID, EXCHANGE_ID, OCCURRED_AT));

        assertEquals(1, messageRepository.saveCount);
        ChatMessage saved = messageRepository.messages.get(0);
        CardContent content = assertInstanceOf(CardContent.class, saved.getContent());
        assertEquals(ROOM_ID, saved.getChatRoomId());
        assertEquals(CardType.APPOINTMENT_PROPOSAL, content.cardType());
        assertEquals(APPOINTMENT_ID, content.targetId());
        assertEquals("appointment:31:proposed:room:51:card-created", saved.getServerEventKey());
        assertEquals(List.of(new ChatMessageChanged(saved.getId(), ChatMessageChangeType.CREATED)), publishedEvents);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-4")
    @DisplayName("같은 약속 제안 event key가 이미 저장됐으면 저장과 발행을 반복하지 않는다")
    void createAppointmentProposal_duplicateEvent_isNoOp() {
        AppointmentProposed event = new AppointmentProposed(APPOINTMENT_ID, EXCHANGE_ID, OCCURRED_AT);
        service.createAppointmentProposal(event);
        int savesAfterFirstHandling = messageRepository.saveCount;
        publishedEvents.clear();

        service.createAppointmentProposal(event);

        assertEquals(savesAfterFirstHandling, messageRepository.saveCount);
        assertEquals(List.of(), publishedEvents);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-3")
    @DisplayName("제안 철회는 기존 제안 카드 행에 새 event key를 반영하고 UPDATED를 발행한다")
    void resolveAppointmentProposal_updatesExistingCardAndPublishesUpdated() {
        service.createAppointmentProposal(new AppointmentProposed(APPOINTMENT_ID, EXCHANGE_ID, OCCURRED_AT));
        ChatMessage original = messageRepository.messages.get(0);
        publishedEvents.clear();

        service.resolveAppointmentProposal(new AppointmentProposalResolved(
                APPOINTMENT_ID, EXCHANGE_ID, AppointmentProposalResolution.WITHDRAWN,
                OCCURRED_AT.plusSeconds(60)));

        assertEquals(1, messageRepository.messages.size());
        ChatMessage updated = messageRepository.messages.get(0);
        assertEquals(original.getId(), updated.getId());
        assertEquals("appointment:31:withdrawn:room:51:proposal-updated", updated.getServerEventKey());
        assertEquals(List.of(new ChatMessageChanged(updated.getId(), ChatMessageChangeType.UPDATED)), publishedEvents);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-3")
    @DisplayName("처리할 제안 카드가 없으면 데이터 불일치를 성공으로 숨기지 않는다")
    void resolveAppointmentProposal_missingCard_throws() {
        AppointmentProposalResolved event = new AppointmentProposalResolved(
                APPOINTMENT_ID, EXCHANGE_ID, AppointmentProposalResolution.REJECTED, OCCURRED_AT);

        assertThrows(IllegalStateException.class, () -> service.resolveAppointmentProposal(event));
        assertEquals(List.of(), publishedEvents);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-7")
    @DisplayName("약속 확정은 자동 거절된 다른 방 제안 카드를 갱신하고 예약 선점 안내를 남긴다")
    void confirmAppointment_updatesAutoRejectedRoomAndCreatesReservedMessage() {
        Long rejectedAppointmentId = 32L;
        Long rejectedExchangeId = 42L;
        Long rejectedRoomId = 52L;
        roomRepository.exchangeRoomIds.put(rejectedExchangeId, rejectedRoomId);
        exchangePort.appointmentExchanges = List.of(
                new ChatAppointmentExchange(rejectedAppointmentId, rejectedExchangeId));
        service.createAppointmentProposal(new AppointmentProposed(APPOINTMENT_ID, EXCHANGE_ID, OCCURRED_AT));
        service.createAppointmentProposal(new AppointmentProposed(
                rejectedAppointmentId, rejectedExchangeId, OCCURRED_AT));
        publishedEvents.clear();

        service.confirmAppointment(new AppointmentConfirmed(
                APPOINTMENT_ID, EXCHANGE_ID, List.of(rejectedAppointmentId), List.of(61L),
                OCCURRED_AT.plusSeconds(60)));

        ChatMessage rejectedCard = messageRepository.findCard(
                rejectedRoomId, CardType.APPOINTMENT_PROPOSAL, rejectedAppointmentId).orElseThrow();
        assertEquals("appointment:31:confirmed:auto-rejected:32:room:52:proposal-updated",
                rejectedCard.getServerEventKey());
        assertEquals(List.of(SystemMessageCode.APPOINTMENT_RESERVED_ELSEWHERE),
                messageRepository.systemCodes(rejectedRoomId));
        assertEquals(4, publishedEvents.size());
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-7")
    @DisplayName("약속 취소는 관련 target 방과 첨부 글 교환 방에 재개 안내를 방별 한 번 남긴다")
    void cancelAppointment_createsReopenedMessageInEveryOtherRelatedRoom() {
        Long directRoomId = 52L;
        Long offeredExchangeId = 43L;
        Long offeredRoomId = 53L;
        roomRepository.relatedRooms = List.of(room(directRoomId, 42L, 61L), room(directRoomId, 42L, 61L));
        roomRepository.exchangeRoomIds.put(offeredExchangeId, offeredRoomId);
        exchangePort.offeredPostExchangeIds = List.of(offeredExchangeId, offeredExchangeId);

        service.cancelAppointment(new AppointmentCanceled(
                APPOINTMENT_ID, EXCHANGE_ID, List.of(61L), AppointmentCancellationSource.DIRECT, OCCURRED_AT));

        assertEquals(List.of(SystemMessageCode.APPOINTMENT_CANCELED), messageRepository.systemCodes(ROOM_ID));
        assertEquals(List.of(SystemMessageCode.APPOINTMENT_REOPENED), messageRepository.systemCodes(directRoomId));
        assertEquals(List.of(SystemMessageCode.APPOINTMENT_REOPENED), messageRepository.systemCodes(offeredRoomId));
        assertEquals(List.of(ROOM_ID, directRoomId, offeredRoomId), roomRepository.lockedRoomIds);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-1")
    @DisplayName("게시글 수정은 target 방과 첨부 글 교환 방에 서로 다른 시스템 코드를 남긴다")
    void updateTargetPost_distinguishesTargetAndAttachedRooms() {
        Long targetRoomId = 52L;
        Long offeredExchangeId = 43L;
        Long offeredRoomId = 53L;
        roomRepository.relatedRooms = List.of(room(targetRoomId, 42L, 61L));
        roomRepository.exchangeRoomIds.put(offeredExchangeId, offeredRoomId);
        exchangePort.offeredPostExchangeIds = List.of(offeredExchangeId);

        service.updateTargetPost(new PostUpdated(61L, 101L, "수정된 글", OCCURRED_AT));

        assertEquals(List.of(SystemMessageCode.TARGET_POST_UPDATED), messageRepository.systemCodes(targetRoomId));
        assertEquals(List.of(SystemMessageCode.ATTACHED_POST_UPDATED), messageRepository.systemCodes(offeredRoomId));
    }

    private static ChatRoom room(Long roomId, Long exchangeId, Long postId) {
        return ChatRoom.of(roomId, exchangeId, postId, 101L, List.of(), OCCURRED_AT, OCCURRED_AT);
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private final Map<Long, Long> exchangeRoomIds = new HashMap<>();
        private final List<Long> lockedRoomIds = new ArrayList<>();
        private List<ChatRoom> relatedRooms = List.of();
        @Override public ChatRoom save(ChatRoom chatRoom) { throw new AssertionError("타임라인 처리는 방을 저장하지 않는다"); }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.empty(); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) {
            lockedRoomIds.add(id);
            Optional<ChatRoom> relatedRoom = relatedRooms.stream()
                    .filter(room -> room.getId().equals(id))
                    .findFirst();
            if (relatedRoom.isPresent()) {
                return relatedRoom;
            }
            return exchangeRoomIds.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(id))
                    .findFirst()
                    .map(entry -> room(id, entry.getKey(), 0L));
        }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
            return Optional.ofNullable(exchangeRoomIds.get(exchangeId));
        }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return relatedRooms; }
    }

    private static final class FakeChatTimelineExchangePort implements ChatTimelineExchangePort {
        private List<ChatAppointmentExchange> appointmentExchanges = List.of();
        private List<Long> offeredPostExchangeIds = List.of();

        @Override
        public List<ChatAppointmentExchange> findAppointmentExchanges(Collection<Long> appointmentIds) {
            return appointmentExchanges;
        }

        @Override
        public List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds) {
            return offeredPostExchangeIds;
        }
    }

    private static final class FakeChatMessageRepository implements ChatMessageRepository {
        private final List<ChatMessage> messages = new ArrayList<>();
        private int saveCount;

        @Override
        public ChatMessage save(ChatMessage message) {
            saveCount++;
            ChatMessage saved = ChatMessage.of(
                    message.getId() == null ? (long) (messages.size() + 1) : message.getId(),
                    message.getChatRoomId(), message.getSenderUserId(), message.getType(), message.getContent(),
                    message.getClientMessageId(), message.getRequestFingerprint(), message.getServerEventKey(),
                    message.getCreatedAt() == null ? OCCURRED_AT : message.getCreatedAt(),
                    message.getUpdatedAt() == null ? OCCURRED_AT : message.getUpdatedAt());
            messages.removeIf(existing -> existing.getId().equals(saved.getId()));
            messages.add(saved);
            return saved;
        }

        @Override public Optional<ChatMessage> findById(Long id) {
            return messages.stream().filter(message -> message.getId().equals(id)).findFirst();
        }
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
        @Override public Optional<ChatMessage> findByServerEventKey(String serverEventKey) {
            return messages.stream().filter(message -> serverEventKey.equals(message.getServerEventKey())).findFirst();
        }
        @Override public Optional<ChatMessage> findCard(Long chatRoomId, CardType cardType, Long targetId) {
            return messages.stream()
                    .filter(message -> message.getChatRoomId().equals(chatRoomId))
                    .filter(message -> message.getType() == ChatMessageType.CARD)
                    .filter(message -> message.getContent() instanceof CardContent card
                            && card.cardType() == cardType && card.targetId().equals(targetId))
                    .findFirst();
        }

        private List<SystemMessageCode> systemCodes(Long chatRoomId) {
            return messages.stream()
                    .filter(message -> message.getChatRoomId().equals(chatRoomId))
                    .filter(message -> message.getContent() instanceof SystemContent)
                    .map(message -> ((SystemContent) message.getContent()).code())
                    .toList();
        }
    }
}
