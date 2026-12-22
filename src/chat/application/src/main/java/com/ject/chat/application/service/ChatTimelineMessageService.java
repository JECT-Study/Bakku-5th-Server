package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatAppointmentExchange;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.application.event.ChatRoomStateChangeReason;
import com.ject.chat.application.event.ChatRoomStateChanged;
import com.ject.chat.application.port.ChatTimelineExchangePort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.SystemLinkType;
import com.ject.chat.domain.domain.message.SystemMessageCode;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentConfirmed;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.AppointmentProposed;
import com.ject.common.event.exchange.ExchangeConfirmationOpened;
import com.ject.common.event.exchange.ExchangeNewItemUpdated;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.post.PostDeleted;
import com.ject.common.event.post.PostUpdated;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * exchange·post 의미 이벤트를 카드·시스템 메시지 저장·갱신으로 바꾸고, 실제 변경이 있을 때만
 * {@link ChatMessageChanged}를 발행한다 (#204). 저장·갱신·발행은 이 서비스가 시작하는 chat 트랜잭션 안에서
 * 끝난다. 각 처리는 실제 저장 전에 대상 방을 모두 오름차순으로 잠가(row lock) 같은 방·같은 event의 동시 처리를
 * 직렬화하고 여러 방을 다루는 이벤트끼리 잠금 순서를 통일해 교착을 막는다 (#204, R2-1)
 */
@Service
@RequiredArgsConstructor
public class ChatTimelineMessageService {

    private static final String APPOINTMENT_CANCELED_TEXT = "약속이 취소됐어요";
    private static final String APPOINTMENT_RESERVED_ELSEWHERE_TEXT = "다른 곳에서 먼저 약속이 잡혀 이 제안은 더 진행할 수 없어요";
    private static final String APPOINTMENT_REOPENED_TEXT = "선점이 풀려 다시 약속을 잡을 수 있어요";
    private static final String OTHER_EXCHANGE_COMPLETED_TEXT = "다른 분과 교환이 완료됐어요";
    private static final String NEW_ITEM_UPDATED_TEXT = "상대가 새로 작성한 아이템 내용이 수정됐어요";
    private static final String TARGET_POST_UPDATED_TEXT = "요청한 교환글이 수정됐어요";
    private static final String TARGET_POST_DELETED_TEXT = "요청한 교환글이 삭제됐어요";
    private static final String ATTACHED_POST_UPDATED_TEXT = "내가 첨부한 교환글이 수정됐어요";
    private static final String ATTACHED_POST_DELETED_TEXT = "내가 첨부한 교환글을 삭제했어요";

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatTimelineExchangePort chatTimelineExchangePort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 약속 제안. 해당 교환 방에 APPOINTMENT_PROPOSAL 카드를 생성한다 (AC-1, AC-2)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createAppointmentProposal(AppointmentProposed event) {
        Long roomId = roomOfExchange(event.exchangeId());
        lockRooms(Set.of(roomId), event.appointmentId());

        String key = "appointment:" + event.appointmentId() + ":proposed:room:" + roomId + ":card-created";
        createCardIfAbsent(roomId, CardType.APPOINTMENT_PROPOSAL, event.appointmentId(), key);
    }

    /**
     * 교환 확인 개시. 방에 EXCHANGE_CONFIRMATION 카드를 한 번만 생성한다. 실패하면 exchange 쪽은 롤백되지 않고
     * 다음 job 실행이 같은 후보로 다시 시도한다 (#330)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void openExchangeConfirmation(ExchangeConfirmationOpened event) {
        Long roomId = roomOfExchange(event.exchangeId());
        lockRooms(Set.of(roomId), event.appointmentId());

        String key = "appointment:" + event.appointmentId() + ":confirmation-opened:room:" + roomId
                + ":card-created";
        if (createCardIfAbsent(roomId, CardType.EXCHANGE_CONFIRMATION, event.appointmentId(), key)) {
            publishRoomStateChanged(Set.of(roomId), ChatRoomStateChangeReason.APPOINTMENT_CHANGED);
        }
    }

    /**
     * 제안 철회·거절. 기존 제안 카드를 새 event key로 갱신한다 (AC-3)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resolveAppointmentProposal(AppointmentProposalResolved event) {
        Long roomId = roomOfExchange(event.exchangeId());
        lockRooms(Set.of(roomId), event.appointmentId());

        String resolution = event.resolution().name().toLowerCase();
        String key = "appointment:" + event.appointmentId() + ":" + resolution + ":room:" + roomId
                + ":proposal-updated";
        updateProposalCard(roomId, event.appointmentId(), key, event.occurredAt());
    }

    /**
     * 약속 확정. 기존 제안 카드를 갱신하고 APPOINTMENT_CONFIRMED 카드를 생성한다. 이 확정으로 자동 거절된 다른
     * 방의 제안 카드도 갱신하고 APPOINTMENT_RESERVED_ELSEWHERE를 생성한다 (AC-1, AC-7)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void confirmAppointment(AppointmentConfirmed event) {
        Long roomId = roomOfExchange(event.exchangeId());
        Map<Long, Long> rejectedRoomIdByAppointmentId = resolveAutoRejectedRoomIds(event);
        Set<Long> allRoomIds = new LinkedHashSet<>(rejectedRoomIdByAppointmentId.values());
        allRoomIds.add(roomId);
        lockRooms(allRoomIds, event.appointmentId());

        Set<Long> changedRoomIds = new LinkedHashSet<>();
        String confirmedKey = "appointment:" + event.appointmentId() + ":confirmed:room:" + roomId
                + ":proposal-updated";
        if (updateProposalCard(roomId, event.appointmentId(), confirmedKey, event.occurredAt())) {
            changedRoomIds.add(roomId);
        }
        String createdKey = "appointment:" + event.appointmentId() + ":confirmed:room:" + roomId
                + ":confirmed-card-created";
        if (createCardIfAbsent(roomId, CardType.APPOINTMENT_CONFIRMED, event.appointmentId(), createdKey)) {
            changedRoomIds.add(roomId);
        }

        for (Map.Entry<Long, Long> entry : rejectedRoomIdByAppointmentId.entrySet()) {
            Long rejectedAppointmentId = entry.getKey();
            Long rejectedRoomId = entry.getValue();
            String updateKey = "appointment:" + event.appointmentId() + ":confirmed:auto-rejected:"
                    + rejectedAppointmentId + ":room:" + rejectedRoomId + ":proposal-updated";
            if (updateProposalCard(rejectedRoomId, rejectedAppointmentId, updateKey, event.occurredAt())) {
                changedRoomIds.add(rejectedRoomId);
            }
            String reservedKey = "appointment:" + event.appointmentId() + ":confirmed:auto-rejected:"
                    + rejectedAppointmentId + ":room:" + rejectedRoomId + ":reserved-elsewhere-created";
            if (createSystemIfAbsent(rejectedRoomId, SystemMessageCode.APPOINTMENT_RESERVED_ELSEWHERE,
                    APPOINTMENT_RESERVED_ELSEWHERE_TEXT, null, null, reservedKey)) {
                changedRoomIds.add(rejectedRoomId);
            }
        }

        publishRoomStateChanged(changedRoomIds, ChatRoomStateChangeReason.APPOINTMENT_CHANGED);
    }

    /**
     * 자동 거절된 각 약속의 교환 관계를 한 번의 port 호출로 조회해 그 교환의 방 ID로 바꾼다. 관계가 없거나 그
     * 교환의 방이 없으면 성공으로 숨기지 않고 명시적으로 실패한다
     */
    private Map<Long, Long> resolveAutoRejectedRoomIds(AppointmentConfirmed event) {
        List<Long> rejectedAppointmentIds = event.autoRejectedAppointmentIds();
        if (rejectedAppointmentIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> exchangeIdByAppointmentId = chatTimelineExchangePort
                .findAppointmentExchanges(rejectedAppointmentIds).stream()
                .collect(Collectors.toMap(ChatAppointmentExchange::appointmentId, ChatAppointmentExchange::exchangeId));
        Map<Long, Long> roomIdByAppointmentId = new LinkedHashMap<>();
        for (Long rejectedAppointmentId : rejectedAppointmentIds) {
            Long rejectedExchangeId = exchangeIdByAppointmentId.get(rejectedAppointmentId);
            if (rejectedExchangeId == null) {
                throw new IllegalStateException(
                        "자동 거절된 약속의 교환 관계가 없습니다. appointmentId=" + rejectedAppointmentId);
            }
            roomIdByAppointmentId.put(rejectedAppointmentId, roomOfExchange(rejectedExchangeId));
        }
        return roomIdByAppointmentId;
    }

    /**
     * 약속 취소·못 만남. APPOINTMENT_CANCELED를 생성하고, 선점이 풀린 다른 관련 방(대상 글·첨부 글 교환)에
     * APPOINTMENT_REOPENED를 방별 한 번 생성한다 (AC-1, AC-7)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelAppointment(AppointmentCanceled event) {
        Long roomId = roomOfExchange(event.exchangeId());
        Set<Long> otherRoomIds = relatedOtherRoomIds(roomId, event.relatedPostIds());
        Set<Long> allRoomIds = new LinkedHashSet<>(otherRoomIds);
        allRoomIds.add(roomId);
        lockRooms(allRoomIds, event.appointmentId());

        Set<Long> changedRoomIds = new LinkedHashSet<>();
        String source = event.source().name().toLowerCase();
        String key = "appointment:" + event.appointmentId() + ":" + source + ":room:" + roomId
                + ":canceled-message-created";
        if (createSystemIfAbsent(roomId, SystemMessageCode.APPOINTMENT_CANCELED, APPOINTMENT_CANCELED_TEXT, null,
                null, key)) {
            changedRoomIds.add(roomId);
        }

        for (Long otherRoomId : otherRoomIds) {
            String reopenedKey = "appointment:" + event.appointmentId() + ":" + source + ":reopened:room:"
                    + otherRoomId + ":message-created";
            if (createSystemIfAbsent(otherRoomId, SystemMessageCode.APPOINTMENT_REOPENED, APPOINTMENT_REOPENED_TEXT,
                    null, null, reopenedKey)) {
                changedRoomIds.add(otherRoomId);
            }
        }

        publishRoomStateChanged(changedRoomIds, ChatRoomStateChangeReason.APPOINTMENT_CHANGED);
    }

    /**
     * 교환 완료. 완료 방에 EXCHANGE_COMPLETED 카드를 생성하고, 다른 관련 방(대상 글·첨부 글 교환)에
     * OTHER_EXCHANGE_COMPLETED를 방별 한 번 생성한다 (AC-1, AC-7)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void completeExchangeTimeline(ExchangeTimelineCompleted event) {
        Long roomId = roomOfExchange(event.exchangeId());
        Set<Long> otherRoomIds = relatedOtherRoomIds(roomId, event.relatedPostIds());
        Set<Long> allRoomIds = new LinkedHashSet<>(otherRoomIds);
        allRoomIds.add(roomId);
        lockRooms(allRoomIds, event.exchangeId());

        Set<Long> changedRoomIds = new LinkedHashSet<>();
        String cardKey = "exchange:" + event.exchangeId() + ":completed:room:" + roomId + ":card-created";
        if (createCardIfAbsent(roomId, CardType.EXCHANGE_COMPLETED, event.exchangeId(), cardKey)) {
            changedRoomIds.add(roomId);
        }

        for (Long otherRoomId : otherRoomIds) {
            String key = "exchange:" + event.exchangeId() + ":completed:other:room:" + otherRoomId
                    + ":message-created";
            if (createSystemIfAbsent(otherRoomId, SystemMessageCode.OTHER_EXCHANGE_COMPLETED,
                    OTHER_EXCHANGE_COMPLETED_TEXT, null, null, key)) {
                changedRoomIds.add(otherRoomId);
            }
        }

        publishRoomStateChanged(changedRoomIds, ChatRoomStateChangeReason.EXCHANGE_STATE_CHANGED);
    }

    /**
     * 새로 작성한 제품 수정. 해당 방에 NEW_ITEM_UPDATED 시스템 메시지를 생성한다
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateNewItem(ExchangeNewItemUpdated event) {
        Long roomId = roomOfExchange(event.exchangeId());
        lockRooms(Set.of(roomId), event.exchangeId());

        String key = "exchange:" + event.exchangeId() + ":new-item-updated:room:" + roomId + ":message-created";
        createSystemIfAbsent(roomId, SystemMessageCode.NEW_ITEM_UPDATED, NEW_ITEM_UPDATED_TEXT, null, null, key);
    }

    /**
     * 대상 교환글 수정. 그 글을 요청한 target 방에는 TARGET_POST_UPDATED를, 첨부로만 쓰인 방에는
     * ATTACHED_POST_UPDATED를 생성한다. 같은 방이 양쪽에 있으면 target만 반영한다. 시스템 메시지 key에
     * updatedAt을 포함해 서로 다른 수정은 별도 메시지로 남기고 동일 이벤트 재처리만 막는다 (#234, AC-5). 방별로
     * 작성자를 제외한 남아 있는 참여자에게 POST_UPDATED를 발행한다. notification BC의 재처리 복구 기회를 위해
     * 시스템 메시지가 이미 있어도 같은 key로 다시 발행한다 (#234, AC-1, AC-5)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateTargetPost(PostUpdated event) {
        Set<Long> targetRoomIds = targetRoomIds(List.of(event.postId()));
        Set<Long> attachedOnlyRoomIds = attachedOnlyRoomIds(List.of(event.postId()), targetRoomIds);
        Set<Long> allRoomIds = new LinkedHashSet<>(targetRoomIds);
        allRoomIds.addAll(attachedOnlyRoomIds);
        Map<Long, ChatRoom> lockedRooms = lockRooms(allRoomIds, event.postId());

        Set<Long> changedRoomIds = new LinkedHashSet<>();
        for (Long roomId : targetRoomIds) {
            String key = "post:" + event.postId() + ":updated:" + event.updatedAt() + ":room:" + roomId
                    + ":message-created";
            if (createSystemIfAbsent(roomId, SystemMessageCode.TARGET_POST_UPDATED, TARGET_POST_UPDATED_TEXT,
                    SystemLinkType.POST, event.postId(), key)) {
                changedRoomIds.add(roomId);
            }
            notifyPostUpdated(lockedRooms.get(roomId), event);
        }
        for (Long roomId : attachedOnlyRoomIds) {
            String key = "post:" + event.postId() + ":updated:" + event.updatedAt() + ":attached:room:" + roomId
                    + ":message-created";
            if (createSystemIfAbsent(roomId, SystemMessageCode.ATTACHED_POST_UPDATED, ATTACHED_POST_UPDATED_TEXT,
                    SystemLinkType.POST, event.postId(), key)) {
                changedRoomIds.add(roomId);
            }
            notifyPostUpdated(lockedRooms.get(roomId), event);
        }

        publishRoomStateChanged(changedRoomIds, ChatRoomStateChangeReason.POST_UPDATED);
    }

    /**
     * 대상 교환글 삭제. target 방에는 TARGET_POST_DELETED(링크 없음)를, 첨부로만 쓰인 방에는
     * ATTACHED_POST_DELETED(링크 없음)를 생성해 서로 다른 타임라인 의미로 구분한다 (#247, AC-1, AC-2). 시스템
     * 메시지 key에 deletedAt을 포함해 동일 이벤트 재처리만 중복 방지한다 (#234, AC-5). 방별로 작성자를 제외한
     * 남아 있는 참여자에게 target 방은 POST_DELETED를, 첨부 방은 ATTACHED_ITEM_DELETED를 발행한다 (#234,
     * AC-2 / #247, AC-2)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deleteTargetPost(PostDeleted event) {
        Set<Long> targetRoomIds = targetRoomIds(List.of(event.postId()));
        Set<Long> attachedOnlyRoomIds = attachedOnlyRoomIds(List.of(event.postId()), targetRoomIds);
        Set<Long> allRoomIds = new LinkedHashSet<>(targetRoomIds);
        allRoomIds.addAll(attachedOnlyRoomIds);
        Map<Long, ChatRoom> lockedRooms = lockRooms(allRoomIds, event.postId());

        Set<Long> changedRoomIds = new LinkedHashSet<>();
        for (Long roomId : targetRoomIds) {
            String key = "post:" + event.postId() + ":deleted:" + event.deletedAt() + ":room:" + roomId
                    + ":message-created";
            if (createSystemIfAbsent(roomId, SystemMessageCode.TARGET_POST_DELETED, TARGET_POST_DELETED_TEXT, null,
                    null, key)) {
                changedRoomIds.add(roomId);
            }
            notifyPostDeleted(lockedRooms.get(roomId), event, NotificationType.POST_DELETED);
        }
        for (Long roomId : attachedOnlyRoomIds) {
            String key = "post:" + event.postId() + ":deleted:" + event.deletedAt() + ":attached:room:" + roomId
                    + ":message-created";
            if (createSystemIfAbsent(roomId, SystemMessageCode.ATTACHED_POST_DELETED, ATTACHED_POST_DELETED_TEXT, null,
                    null, key)) {
                changedRoomIds.add(roomId);
            }
            notifyPostDeleted(lockedRooms.get(roomId), event, NotificationType.ATTACHED_ITEM_DELETED);
        }

        publishRoomStateChanged(changedRoomIds, ChatRoomStateChangeReason.POST_UPDATED);
    }

    /**
     * 수정 후 제목을 productName으로 담아 방의 남아 있는 상대에게 POST_UPDATED를 발행한다 (#234, AC-1, AC-7)
     */
    private void notifyPostUpdated(ChatRoom room, PostUpdated event) {
        String notificationKey = "post:" + event.postId() + ":updated:" + event.updatedAt() + ":room:"
                + room.getId();
        Map<String, String> params = Map.of(NotificationRequested.PRODUCT_NAME, event.title());
        notifyRoomParticipants(room, NotificationType.POST_UPDATED, event.authorId(), params, notificationKey);
    }

    /**
     * 삭제된 글 조회에 의존하지 않고 방의 남아 있는 상대에게 문구 파라미터 없이 알림을 발행한다. target 방은
     * POST_DELETED, 첨부 전용 방은 ATTACHED_ITEM_DELETED로 알림 타입만 다르고 키 형식은 같다 (#234, AC-2,
     * AC-7 / #247, AC-2)
     */
    private void notifyPostDeleted(ChatRoom room, PostDeleted event, NotificationType type) {
        String notificationKey = "post:" + event.postId() + ":deleted:" + event.deletedAt() + ":room:"
                + room.getId();
        notifyRoomParticipants(room, type, event.authorId(), Map.of(), notificationKey);
    }

    /**
     * 글 작성자를 제외하고 나간(hasLeft) 참여자를 뺀 현재 참여자에게 방별로 NotificationRequested를
     * 발행한다. 방 알림이 꺼진 참여자도 receiver로는 포함해 앱 내 알림은 저장하되 푸시 대상에서만 뺀다
     * (#234, AC-3, AC-6)
     */
    private void notifyRoomParticipants(ChatRoom room, NotificationType type, Long authorId,
                                         Map<String, String> params, String notificationKey) {
        NotificationRequested.Target target =
                new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, room.getId());
        for (ChatParticipant participant : room.getParticipants()) {
            if (participant.getMemberId().equals(authorId) || participant.hasLeft()) {
                continue;
            }
            Long receiverId = participant.getMemberId();
            List<Long> pushReceiverIds = participant.isNotificationEnabled() ? List.of(receiverId) : List.of();
            eventPublisher.publishEvent(new NotificationRequested(type, List.of(receiverId), authorId, target,
                    params, null, null, notificationKey, pushReceiverIds));
        }
    }

    private Long roomOfExchange(Long exchangeId) {
        return chatRoomRepository.findChatRoomIdByExchangeId(exchangeId)
                .orElseThrow(() -> new IllegalStateException("교환에 연결된 채팅방이 없습니다. exchangeId=" + exchangeId));
    }

    /**
     * 대상 방을 중복 없이 오름차순으로 행 잠금하고, 잠근 ChatRoom을 방 ID로 돌려준다. 같은 방·같은 event의
     * 동시 처리를 직렬화하고, 여러 방을 다루는 호출끼리 잠금 순서를 통일해 교착을 막는다. 잠글 방이 사라졌으면
     * aggregate ID와 방 ID를 남기고 명시적으로 실패한다 (#204, R2-1). 호출자가 잠근 ChatRoom을 재사용하면
     * 참여자·방 알림 설정 조회를 다시 하지 않아도 된다 (#234)
     */
    private Map<Long, ChatRoom> lockRooms(Collection<Long> roomIds, Object aggregateId) {
        Map<Long, ChatRoom> lockedRooms = new LinkedHashMap<>();
        for (Long roomId : new TreeSet<>(roomIds)) {
            ChatRoom room = chatRoomRepository.findByIdForUpdate(roomId)
                    .orElseThrow(() -> new IllegalStateException(
                            "잠글 채팅방이 없습니다. aggregateId=" + aggregateId + ", chatRoomId=" + roomId));
            lockedRooms.put(roomId, room);
        }
        return lockedRooms;
    }

    /**
     * 주어진 글을 대상(target)으로 요청한 방 ID (중복 없음)
     */
    private Set<Long> targetRoomIds(Collection<Long> postIds) {
        Set<Long> roomIds = new LinkedHashSet<>();
        for (ChatRoom room : chatRoomRepository.findAllByPostIdIn(postIds)) {
            roomIds.add(room.getId());
        }
        return roomIds;
    }

    /**
     * 주어진 글을 첨부(offered item)로 쓴 교환의 방 ID (중복 없음). 교환은 있는데 연결된 방이 없으면 데이터
     * 불일치이므로 성공처럼 숨기지 않고 명시적으로 실패한다
     */
    private Set<Long> offeredRoomIds(Collection<Long> postIds) {
        Set<Long> roomIds = new LinkedHashSet<>();
        for (Long exchangeId : new LinkedHashSet<>(chatTimelineExchangePort.findExchangeIdsByOfferedPostIds(postIds))) {
            roomIds.add(roomOfExchange(exchangeId));
        }
        return roomIds;
    }

    /**
     * 첨부로만 연결되고 target으로는 연결되지 않은 방 ID. target과 겹치면 target을 우선해 여기서 뺀다
     */
    private Set<Long> attachedOnlyRoomIds(Collection<Long> postIds, Set<Long> targetRoomIds) {
        Set<Long> offered = offeredRoomIds(postIds);
        offered.removeAll(targetRoomIds);
        return offered;
    }

    /**
     * 취소·완료 안내를 받을 다른 관련 방(target·첨부 글 교환, 현재 처리 중인 방 제외). 코드가 하나뿐이라
     * target·첨부를 구분하지 않는다
     */
    private Set<Long> relatedOtherRoomIds(Long ownRoomId, Collection<Long> postIds) {
        Set<Long> roomIds = new LinkedHashSet<>(targetRoomIds(postIds));
        roomIds.addAll(offeredRoomIds(postIds));
        roomIds.remove(ownRoomId);
        return roomIds;
    }

    /**
     * 카드 자연키(chatRoomId, cardType, targetId)와 server event key가 모두 없을 때만 새 카드를 만든다.
     * 호출 전에 대상 방이 이미 잠겨 있어 같은 key의 동시 저장이 직렬화된다. 실제로 저장했으면 true (#277
     * 상태 변경 이벤트 대상 방 판정에 쓰인다)
     */
    private boolean createCardIfAbsent(Long roomId, CardType cardType, Long targetId, String serverEventKey) {
        if (chatMessageRepository.findByServerEventKey(serverEventKey).isPresent()) {
            return false;
        }
        if (chatMessageRepository.findCard(roomId, cardType, targetId).isPresent()) {
            return false;
        }
        ChatMessage card = ChatMessage.createCard(roomId, new CardContent(cardType, targetId), serverEventKey);
        publishCreated(chatMessageRepository.save(card));
        return true;
    }

    /**
     * 같은 source event key가 이미 반영됐으면 no-op이고, 제안 카드가 없으면 데이터 불일치로 명시적 실패한다
     * (AC-3, AC-4). 호출 전에 대상 방이 이미 잠겨 있어 같은 key의 동시 처리가 직렬화된다. 실제로 갱신했으면
     * true (#277 상태 변경 이벤트 대상 방 판정에 쓰인다)
     */
    private boolean updateProposalCard(Long roomId, Long appointmentId, String serverEventKey, Instant occurredAt) {
        if (chatMessageRepository.findByServerEventKey(serverEventKey).isPresent()) {
            return false;
        }
        ChatMessage card = chatMessageRepository.findCard(roomId, CardType.APPOINTMENT_PROPOSAL, appointmentId)
                .orElseThrow(() -> new IllegalStateException(
                        "갱신할 제안 카드가 없습니다. chatRoomId=" + roomId + ", appointmentId=" + appointmentId));
        if (serverEventKey.equals(card.getServerEventKey())) {
            return false;
        }
        ChatMessage updated = card.updateCardTransition(serverEventKey, occurredAt);
        publishUpdated(chatMessageRepository.save(updated));
        return true;
    }

    /**
     * 실제로 저장했으면 true (#277 상태 변경 이벤트 대상 방 판정에 쓰인다)
     */
    private boolean createSystemIfAbsent(Long roomId, SystemMessageCode code, String text, SystemLinkType linkType,
                                          Long linkId, String serverEventKey) {
        if (chatMessageRepository.findByServerEventKey(serverEventKey).isPresent()) {
            return false;
        }
        ChatMessage message = ChatMessage.createSystem(roomId, new SystemContent(code, text, linkType, linkId),
                serverEventKey);
        publishCreated(chatMessageRepository.save(message));
        return true;
    }

    private void publishCreated(ChatMessage saved) {
        eventPublisher.publishEvent(new ChatMessageChanged(saved.getId(), ChatMessageChangeType.CREATED));
    }

    private void publishUpdated(ChatMessage saved) {
        eventPublisher.publishEvent(new ChatMessageChanged(saved.getId(), ChatMessageChangeType.UPDATED));
    }

    /**
     * 카드·시스템 메시지 저장·갱신이 실제로 일어난 방만 모아 #277 {@link ChatRoomStateChanged}를 한 번
     * 발행한다. 변경된 방이 없으면(전체 no-op) 발행하지 않는다 (AC-6)
     */
    private void publishRoomStateChanged(Set<Long> changedRoomIds, ChatRoomStateChangeReason reason) {
        if (changedRoomIds.isEmpty()) {
            return;
        }
        eventPublisher.publishEvent(new ChatRoomStateChanged(List.copyOf(changedRoomIds), reason));
    }
}
