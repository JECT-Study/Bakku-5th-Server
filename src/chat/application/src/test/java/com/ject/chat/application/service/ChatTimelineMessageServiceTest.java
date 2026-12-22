package com.ject.chat.application.service;

import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.application.event.ChatRoomStateChangeReason;
import com.ject.chat.application.event.ChatRoomStateChanged;
import com.ject.chat.application.dto.ChatAppointmentExchange;
import com.ject.chat.application.port.ChatTimelineExchangePort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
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
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.common.event.exchange.ExchangeConfirmationOpened;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.post.PostDeleted;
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
    @DisplayName("교환 확인 개시는 카드를 한 번 저장하고 생성·방 상태 이벤트를 한 번씩 발행한다")
    void openExchangeConfirmation_savesIdempotentCardAndPublishesRealtimeEvents() {
        ExchangeConfirmationOpened event = new ExchangeConfirmationOpened(APPOINTMENT_ID, EXCHANGE_ID, OCCURRED_AT);

        service.openExchangeConfirmation(event);

        ChatMessage saved = messageRepository.messages.getFirst();
        CardContent content = assertInstanceOf(CardContent.class, saved.getContent());
        assertEquals(CardType.EXCHANGE_CONFIRMATION, content.cardType());
        assertEquals(APPOINTMENT_ID, content.targetId());
        assertEquals("appointment:31:confirmation-opened:room:51:card-created", saved.getServerEventKey());
        assertEquals(List.of(
                new ChatMessageChanged(saved.getId(), ChatMessageChangeType.CREATED),
                new ChatRoomStateChanged(List.of(ROOM_ID), ChatRoomStateChangeReason.APPOINTMENT_CHANGED)
        ), publishedEvents);

        publishedEvents.clear();
        service.openExchangeConfirmation(event);

        assertEquals(1, messageRepository.messages.size());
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
    @Tag("AC:277-room-state-updated:AC-1")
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
        assertEquals(5, publishedEvents.size());
        assertEquals(List.of(new ChatRoomStateChanged(List.of(ROOM_ID, rejectedRoomId),
                ChatRoomStateChangeReason.APPOINTMENT_CHANGED)), stateChangeEvents());
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-7")
    @Tag("AC:277-room-state-updated:AC-1")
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
        assertEquals(List.of(new ChatRoomStateChanged(List.of(ROOM_ID, directRoomId, offeredRoomId),
                ChatRoomStateChangeReason.APPOINTMENT_CHANGED)), stateChangeEvents());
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

    @Test
    @Tag("AC:234-post-change-notification:AC-1")
    @Tag("AC:234-post-change-notification:AC-4")
    @Tag("AC:234-post-change-notification:AC-7")
    @DisplayName("게시글 수정은 대상·첨부 방의 남아 있는 상대에게 실제 방 target 알림을 방별 한 번 발행한다")
    void updateTargetPost_notifiesRemainingCounterpartPerRoom() {
        Long postId = 61L;
        Long authorId = 101L;
        Long targetRoomId = 52L;
        Long attachedExchangeId = 43L;
        Long attachedRoomId = 53L;
        roomRepository.relatedRooms = List.of(
                room(targetRoomId, 42L, postId, participant(201L, ChatParticipantRole.REQUESTER, true, null),
                        participant(authorId, ChatParticipantRole.OWNER, true, null)),
                room(targetRoomId, 42L, postId, participant(201L, ChatParticipantRole.REQUESTER, true, null),
                        participant(authorId, ChatParticipantRole.OWNER, true, null)));
        roomRepository.exchangeRoomIds.put(attachedExchangeId, attachedRoomId);
        roomRepository.roomsById.put(attachedRoomId,
                room(attachedRoomId, attachedExchangeId, 99L,
                        participant(authorId, ChatParticipantRole.REQUESTER, true, null),
                        participant(202L, ChatParticipantRole.OWNER, true, null)));
        exchangePort.offeredPostExchangeIds = List.of(attachedExchangeId, attachedExchangeId);

        service.updateTargetPost(new PostUpdated(postId, authorId, "수정된 글", OCCURRED_AT));

        List<NotificationRequested> notifications = notificationEvents();
        assertEquals(2, notifications.size());
        assertNotification(notifications.get(0), NotificationType.POST_UPDATED, 201L, authorId, targetRoomId,
                "수정된 글", List.of(201L));
        assertNotification(notifications.get(1), NotificationType.POST_UPDATED, 202L, authorId, attachedRoomId,
                "수정된 글", List.of(202L));
    }

    @Test
    @Tag("AC:234-post-change-notification:AC-2")
    @Tag("AC:234-post-change-notification:AC-3")
    @Tag("AC:234-post-change-notification:AC-6")
    @DisplayName("게시글 삭제는 나간 상대를 제외하고 남아 있는 방 알림 OFF 상대에게 목록 알림만 발행한다")
    void deleteTargetPost_excludesLeftCounterpartAndSuppressesPushWhenRoomNotificationOff() {
        Long postId = 61L;
        Long authorId = 101L;
        Long leftRoomId = 52L;
        Long remainingRoomId = 53L;
        roomRepository.relatedRooms = List.of(
                room(leftRoomId, 42L, postId,
                        participant(201L, ChatParticipantRole.REQUESTER, false, OCCURRED_AT),
                        participant(authorId, ChatParticipantRole.OWNER, true, null)),
                room(remainingRoomId, 43L, postId,
                        participant(202L, ChatParticipantRole.REQUESTER, false, null),
                        participant(authorId, ChatParticipantRole.OWNER, true, OCCURRED_AT)));

        service.deleteTargetPost(new PostDeleted(postId, authorId, OCCURRED_AT));

        List<NotificationRequested> notifications = notificationEvents();
        assertEquals(1, notifications.size());
        assertNotification(notifications.getFirst(), NotificationType.POST_DELETED, 202L, authorId,
                remainingRoomId, null, List.of());
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-3")
    @DisplayName("게시글 삭제는 대상 방과 첨부 전용 방의 메시지·알림 의미를 구분하고 대상 의미를 우선한다")
    void deleteTargetPost_distinguishesTargetAndAttachedDeletion() {
        Long postId = 61L;
        Long authorId = 101L;
        Long targetRoomId = 52L;
        Long attachedExchangeId = 43L;
        Long attachedRoomId = 53L;
        Long overlappingExchangeId = 44L;
        roomRepository.relatedRooms = List.of(room(targetRoomId, 42L, postId,
                participant(201L, ChatParticipantRole.REQUESTER, true, null),
                participant(authorId, ChatParticipantRole.OWNER, true, null)));
        roomRepository.exchangeRoomIds.put(attachedExchangeId, attachedRoomId);
        roomRepository.roomsById.put(attachedRoomId,
                room(attachedRoomId, attachedExchangeId, 99L,
                        participant(authorId, ChatParticipantRole.REQUESTER, true, null),
                        participant(202L, ChatParticipantRole.OWNER, false, null)));
        roomRepository.exchangeRoomIds.put(overlappingExchangeId, targetRoomId);
        exchangePort.offeredPostExchangeIds = List.of(attachedExchangeId, overlappingExchangeId);

        service.deleteTargetPost(new PostDeleted(postId, authorId, OCCURRED_AT));

        List<ChatMessage> targetMessages = messageRepository.messages.stream()
                .filter(message -> message.getChatRoomId().equals(targetRoomId))
                .toList();
        List<ChatMessage> attachedMessages = messageRepository.messages.stream()
                .filter(message -> message.getChatRoomId().equals(attachedRoomId))
                .toList();
        assertEquals(1, targetMessages.size());
        assertEquals("TARGET_POST_DELETED",
                assertInstanceOf(SystemContent.class, targetMessages.getFirst().getContent()).code().name());
        assertEquals(1, attachedMessages.size());
        SystemContent attachedContent =
                assertInstanceOf(SystemContent.class, attachedMessages.getFirst().getContent());
        assertEquals("ATTACHED_POST_DELETED", attachedContent.code().name());
        assertEquals("내가 첨부한 교환글을 삭제했어요", attachedContent.text());

        List<NotificationRequested> notifications = notificationEvents();
        assertEquals(2, notifications.size());
        assertNotification(notifications.get(0), NotificationType.POST_DELETED, 201L, authorId, targetRoomId,
                null, List.of(201L));
        assertNotification(notifications.get(1), NotificationType.ATTACHED_ITEM_DELETED, 202L, authorId,
                attachedRoomId, null, List.of());
        assertEquals(List.of(new ChatRoomStateChanged(List.of(targetRoomId, attachedRoomId),
                ChatRoomStateChangeReason.POST_UPDATED)), stateChangeEvents());
    }

    @Test
    @DisplayName("동일 첨부 삭제 이벤트 재처리는 메시지를 중복 저장하지 않고 같은 알림 키를 재사용한다")
    void deleteTargetPost_attachedDeletion_isIdempotentPerEvent() {
        Long postId = 61L;
        Long authorId = 101L;
        Long attachedExchangeId = 43L;
        Long attachedRoomId = 53L;
        roomRepository.exchangeRoomIds.put(attachedExchangeId, attachedRoomId);
        roomRepository.roomsById.put(attachedRoomId,
                room(attachedRoomId, attachedExchangeId, 99L,
                        participant(authorId, ChatParticipantRole.REQUESTER, true, null),
                        participant(202L, ChatParticipantRole.OWNER, true, null)));
        exchangePort.offeredPostExchangeIds = List.of(attachedExchangeId);
        PostDeleted event = new PostDeleted(postId, authorId, OCCURRED_AT);

        service.deleteTargetPost(event);
        service.deleteTargetPost(event);

        assertEquals(1, messageRepository.systemCodes(attachedRoomId).size());
        List<NotificationRequested> notifications = notificationEvents();
        assertEquals(2, notifications.size());
        assertEquals("post:61:deleted:2026-12-01T01:00:00Z:room:53",
                notifications.getFirst().notificationKey());
        assertEquals(notifications.getFirst().notificationKey(), notifications.getLast().notificationKey());
        assertEquals(NotificationType.ATTACHED_ITEM_DELETED, notifications.getFirst().type());
        assertEquals(NotificationType.ATTACHED_ITEM_DELETED, notifications.getLast().type());
    }

    @Test
    @Tag("AC:234-post-change-notification:AC-5")
    @DisplayName("같은 수정 이벤트 재처리는 같은 키를 쓰고 서로 다른 수정 시각은 별도 메시지와 알림을 만든다")
    void updateTargetPost_isIdempotentPerEventAndDistinctAcrossUpdates() {
        Long postId = 61L;
        Long authorId = 101L;
        Long targetRoomId = 52L;
        roomRepository.relatedRooms = List.of(room(targetRoomId, 42L, postId,
                participant(201L, ChatParticipantRole.REQUESTER, true, null),
                participant(authorId, ChatParticipantRole.OWNER, true, null)));
        PostUpdated first = new PostUpdated(postId, authorId, "첫 수정", OCCURRED_AT);
        PostUpdated second = new PostUpdated(postId, authorId, "두 번째 수정", OCCURRED_AT.plusSeconds(1));

        service.updateTargetPost(first);
        service.updateTargetPost(first);
        service.updateTargetPost(second);

        assertEquals(2, messageRepository.systemCodes(targetRoomId).size());
        List<NotificationRequested> notifications = notificationEvents();
        assertEquals(3, notifications.size());
        assertEquals(notifications.get(0).notificationKey(), notifications.get(1).notificationKey());
        assertEquals("post:61:updated:2026-12-01T01:00:00Z:room:52", notifications.get(0).notificationKey());
        assertEquals("post:61:updated:2026-12-01T01:00:01Z:room:52", notifications.get(2).notificationKey());
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-2")
    @DisplayName("교환 완료는 실제 변경된 완료 방과 관련 방을 한 번에 상태 변경 이벤트로 발행한다")
    void completeExchangeTimeline_publishesStateChangedForEveryChangedRoom() {
        Long otherRoomId = 52L;
        roomRepository.relatedRooms = List.of(room(otherRoomId, 42L, 61L));

        service.completeExchangeTimeline(new ExchangeTimelineCompleted(
                APPOINTMENT_ID, EXCHANGE_ID, List.of(61L), false, OCCURRED_AT));

        assertEquals(List.of(new ChatRoomStateChanged(List.of(ROOM_ID, otherRoomId),
                        ChatRoomStateChangeReason.EXCHANGE_STATE_CHANGED)),
                stateChangeEvents());
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-3")
    @Tag("AC:277-room-state-updated:AC-6")
    @DisplayName("같은 게시글 수정 이벤트 재처리는 상태 변경 이벤트를 중복 발행하지 않는다")
    void updateTargetPost_duplicateEvent_doesNotPublishStateChangedAgain() {
        Long targetRoomId = 52L;
        roomRepository.relatedRooms = List.of(room(targetRoomId, 42L, 61L));
        PostUpdated event = new PostUpdated(61L, 101L, "수정된 글", OCCURRED_AT);

        service.updateTargetPost(event);
        assertEquals(List.of(new ChatRoomStateChanged(List.of(targetRoomId),
                        ChatRoomStateChangeReason.POST_UPDATED)), stateChangeEvents());

        publishedEvents.clear();
        service.updateTargetPost(event);

        assertEquals(List.of(), stateChangeEvents());
    }

    private List<NotificationRequested> notificationEvents() {
        return publishedEvents.stream()
                .filter(NotificationRequested.class::isInstance)
                .map(NotificationRequested.class::cast)
                .toList();
    }

    private List<ChatRoomStateChanged> stateChangeEvents() {
        return publishedEvents.stream()
                .filter(ChatRoomStateChanged.class::isInstance)
                .map(ChatRoomStateChanged.class::cast)
                .toList();
    }

    private static void assertNotification(NotificationRequested notification, NotificationType type,
                                           Long receiverId, Long senderId, Long roomId, String productName,
                                           List<Long> pushReceiverIds) {
        assertEquals(type, notification.type());
        assertEquals(List.of(receiverId), notification.receiverIds());
        assertEquals(senderId, notification.senderId());
        assertEquals(new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, roomId),
                notification.target());
        assertEquals(productName == null ? Map.of() : Map.of(NotificationRequested.PRODUCT_NAME, productName),
                notification.params());
        assertEquals(pushReceiverIds, notification.pushReceiverIds());
    }

    private static ChatRoom room(Long roomId, Long exchangeId, Long postId) {
        return ChatRoom.of(roomId, exchangeId, postId, 101L, List.of(), OCCURRED_AT, OCCURRED_AT);
    }

    private static ChatRoom room(Long roomId, Long exchangeId, Long postId, ChatParticipant... participants) {
        return ChatRoom.of(roomId, exchangeId, postId, participants[0].getMemberId(), List.of(participants),
                OCCURRED_AT, OCCURRED_AT);
    }

    private static ChatParticipant participant(Long memberId, ChatParticipantRole role, boolean notificationEnabled,
                                               Instant leftAt) {
        return ChatParticipant.of(memberId, null, memberId, role, leftAt, notificationEnabled, null,
                OCCURRED_AT, OCCURRED_AT);
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private final Map<Long, Long> exchangeRoomIds = new HashMap<>();
        private final Map<Long, ChatRoom> roomsById = new HashMap<>();
        private final List<Long> lockedRoomIds = new ArrayList<>();
        private List<ChatRoom> relatedRooms = List.of();
        @Override public ChatRoom save(ChatRoom chatRoom) { throw new AssertionError("타임라인 처리는 방을 저장하지 않는다"); }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.empty(); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) {
            lockedRoomIds.add(id);
            if (roomsById.containsKey(id)) {
                return Optional.of(roomsById.get(id));
            }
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
