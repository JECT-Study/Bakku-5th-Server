package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatCounterpartStatus;
import com.ject.chat.api.dto.event.ChatCounterpartStatusData;
import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.event.ChatRoomRemovedData;
import com.ject.chat.api.dto.event.ChatRoomRemovedReason;
import com.ject.chat.api.dto.event.ChatRoomStateData;
import com.ject.chat.api.dto.event.ChatRoomStateReason;
import com.ject.chat.api.dto.event.ChatUserEvent;
import com.ject.chat.api.dto.event.ChatUserEventType;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomRealtimeDeliveryResult;
import com.ject.chat.application.dto.ChatRoomStateDeliveryResult;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.dto.query.GetChatRoomRealtimeDeliveryQuery;
import com.ject.chat.application.dto.query.GetChatRoomStateDeliveriesQuery;
import com.ject.chat.application.dto.query.GetChatTotalUnreadCountQuery;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
import com.ject.chat.application.event.ChatRoomNotificationChanged;
import com.ject.chat.application.event.ChatRoomParticipantLeft;
import com.ject.chat.application.event.ChatRoomStateChangeReason;
import com.ject.chat.application.event.ChatRoomStateChanged;
import com.ject.chat.application.event.ChatUserMessageCreated;
import com.ject.common.core.cqrs.query.QueryBus;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * chat 의미 이벤트 트랜잭션 커밋 뒤({@code AFTER_COMMIT}) #198 사용자 전역·방 상태 이벤트를 발행한다 (#210)
 */
@Component
@RequiredArgsConstructor
public class ChatRoomStateEventListener {

    private static final String USER_CHAT_ROOMS_DESTINATION = "/queue/chat-rooms";

    private final QueryBus queryBus;
    private final SimpMessagingTemplate messagingTemplate;
    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final ChatRoomSnapshotEventPublisher snapshotPublisher;

    @TransactionalEventListener
    public void handle(ChatUserMessageCreated event) {
        ChatMessageDeliveryResult delivery = queryBus.send(new GetServerChatMessageDeliveryQuery(event.messageId()));
        Long chatRoomId = delivery.message().chatRoomId();
        for (Long recipientMemberId : delivery.recipientMemberIds()) {
            ChatRoomRealtimeDeliveryResult realtime = queryBus.send(
                    new GetChatRoomRealtimeDeliveryQuery(chatRoomId, recipientMemberId));
            snapshotPublisher.publishRoomSummaryUpdated(recipientMemberId, chatRoomId, realtime.roomSummary());
            if (!recipientMemberId.equals(event.senderMemberId())) {
                snapshotPublisher.publishTotalUnreadCountUpdated(
                        recipientMemberId, chatRoomId, realtime.totalUnreadCount());
            }
        }
    }

    @TransactionalEventListener
    public void handle(ChatRoomNotificationChanged event) {
        ChatRoomDetailResult detail = queryBus.send(
                new GetChatRoomDetailQuery(event.chatRoomId(), event.memberId()));
        ChatRoomRealtimeDeliveryResult realtime = queryBus.send(
                new GetChatRoomRealtimeDeliveryQuery(event.chatRoomId(), event.memberId()));
        publishRoomStateUpdated(event.memberId(), event.chatRoomId(), detail, ChatRoomStateReason.NOTIFICATION_CHANGED);
        snapshotPublisher.publishRoomSummaryUpdated(event.memberId(), event.chatRoomId(), realtime.roomSummary());
    }

    @TransactionalEventListener
    public void handle(ChatRoomParticipantLeft event) {
        Integer totalUnreadCount = queryBus.send(new GetChatTotalUnreadCountQuery(event.leavingMemberId()));
        publishRoomRemoved(event.leavingMemberId(), event.chatRoomId());
        snapshotPublisher.publishTotalUnreadCountUpdated(event.leavingMemberId(), event.chatRoomId(), totalUnreadCount);

        Long remainingMemberId = event.remainingMemberId();
        if (remainingMemberId == null) {
            return;
        }
        publishCounterpartStatusChanged(remainingMemberId, event.chatRoomId(), event.leavingMemberId());
        ChatRoomDetailResult detail = queryBus.send(
                new GetChatRoomDetailQuery(event.chatRoomId(), remainingMemberId));
        publishRoomStateUpdated(remainingMemberId, event.chatRoomId(), detail,
                ChatRoomStateReason.PARTICIPANT_STATUS_CHANGED);
    }

    /**
     * #277 약속·교환·게시글 상태 변경으로 실제 chat 메시지가 바뀐 방마다 현재 참여자별 최신 CH-2 상태를
     * 다시 조회해 {@code ROOM_STATE_UPDATED}를 보낸다
     */
    @TransactionalEventListener
    public void handle(ChatRoomStateChanged event) {
        ChatRoomStateReason reason = toApiReason(event.reason());
        for (Long chatRoomId : event.chatRoomIds()) {
            List<ChatRoomStateDeliveryResult> deliveries = queryBus.send(
                    new GetChatRoomStateDeliveriesQuery(chatRoomId));
            for (ChatRoomStateDeliveryResult delivery : deliveries) {
                publishRoomStateUpdated(delivery.memberId(), chatRoomId, delivery.detail(), reason);
            }
        }
    }

    private static ChatRoomStateReason toApiReason(ChatRoomStateChangeReason reason) {
        return switch (reason) {
            case APPOINTMENT_CHANGED -> ChatRoomStateReason.APPOINTMENT_CHANGED;
            case EXCHANGE_STATE_CHANGED -> ChatRoomStateReason.EXCHANGE_STATE_CHANGED;
            case POST_UPDATED -> ChatRoomStateReason.POST_UPDATED;
        };
    }

    private void publishRoomRemoved(Long recipientMemberId, Long chatRoomId) {
        ChatUserEvent<ChatRoomRemovedData> event = new ChatUserEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatUserEventType.ROOM_REMOVED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                new ChatRoomRemovedData(ChatRoomRemovedReason.MEMBER_LEFT));
        messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), USER_CHAT_ROOMS_DESTINATION, event);
    }

    private void publishCounterpartStatusChanged(Long recipientMemberId, Long chatRoomId, Long counterpartUserId) {
        ChatRoomEvent<ChatCounterpartStatusData> event = new ChatRoomEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatRoomEventType.COUNTERPART_STATUS_CHANGED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                new ChatCounterpartStatusData(counterpartUserId, ChatCounterpartStatus.LEFT));
        messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), roomDestination(chatRoomId), event);
    }

    private void publishRoomStateUpdated(Long recipientMemberId, Long chatRoomId, ChatRoomDetailResult detail,
                                          ChatRoomStateReason reason) {
        ChatRoomEvent<ChatRoomStateData> event = new ChatRoomEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatRoomEventType.ROOM_STATE_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                ChatRoomStateData.from(detail, reason));
        messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), roomDestination(chatRoomId), event);
    }

    private static String roomDestination(Long chatRoomId) {
        return "/queue/chat-rooms/" + chatRoomId;
    }
}
