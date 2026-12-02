package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.chat.application.dto.LeaveChatRoomResult;
import com.ject.chat.application.dto.command.LeaveChatRoomCommand;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.application.event.ChatRoomParticipantLeft;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.SystemMessageCode;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.command.CommandHandler;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.chat.ChatRoomLeft;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveChatRoomHandler implements CommandHandler<LeaveChatRoomCommand, LeaveChatRoomResult> {

    private static final String COUNTERPART_LEFT_TEXT = "상대가 대화방을 나갔어요";

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatExchangePort chatExchangePort;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public LeaveChatRoomResult handle(LeaveChatRoomCommand command) {
        ChatRoom room = chatRoomRepository.findByIdForUpdate(command.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        Instant now = serviceTime.now();
        ChatRoom leftRoom = room.leaveParticipant(command.memberId(), now);
        ChatParticipant counterpart = room.counterpartOf(command.memberId());

        ChatLeaveExchangeResult exchangeResult = chatExchangePort.leave(room.getExchangeId(), command.memberId());

        // 완료·취소로 인한 다른 방 안내는 ChatRoomLeaveCommandService가 발행하는 semantic event 경로
        // (ExchangeTimelineCompleted · AppointmentCanceled → ChatTimelineMessageService)가 담당한다 (#204, R3)
        saveCounterpartLeftMessage(command.chatRoomId(), command.memberId(), now);
        chatRoomRepository.save(leftRoom);
        Long remainingMemberId = counterpart.hasLeft() ? null : counterpart.getMemberId();
        eventPublisher.publishEvent(
                new ChatRoomParticipantLeft(command.chatRoomId(), command.memberId(), remainingMemberId));
        // 나간 사람의 그 방 알림을 알림 목록에서 지운다. 나간 방은 다시 들어올 수 없다 (X-01-1, E-09-1)
        eventPublisher.publishEvent(new ChatRoomLeft(command.chatRoomId(), command.memberId(), now));
        publishAutoCompletedIfNeeded(exchangeResult, counterpart, command);

        boolean appointmentCanceled = exchangeResult.action() == ChatLeaveExchangeAction.APPOINTMENT_CANCELED;
        return new LeaveChatRoomResult(command.chatRoomId(), appointmentCanceled, false);
    }

    /**
     * 상대 퇴장 안내를 저장하고 성공하면 {@code ChatMessageChanged(CREATED)}를 발행한다. key는 방·퇴장자·퇴장
     * 시각으로 안정적이어서 같은 나가기 결과를 재처리해도 저장·발행을 반복하지 않는다. {@code handle}이 이미
     * 이 방을 행 잠금했으므로 같은 key의 동시 저장은 그 잠금으로 직렬화되고, 별도 경합 재조회는 필요 없다
     * (#204, R2-1, R3)
     */
    private void saveCounterpartLeftMessage(Long chatRoomId, Long leavingMemberId, Instant leftAt) {
        String serverEventKey = "chat-room:" + chatRoomId + ":leave:" + leavingMemberId + ":at:"
                + leftAt.toEpochMilli() + ":counterpart-left-created";
        if (chatMessageRepository.findByServerEventKey(serverEventKey).isPresent()) {
            return;
        }
        ChatMessage message = ChatMessage.createSystem(chatRoomId,
                new SystemContent(SystemMessageCode.COUNTERPART_LEFT, COUNTERPART_LEFT_TEXT, null, null),
                serverEventKey);
        ChatMessage saved = chatMessageRepository.save(message);
        eventPublisher.publishEvent(new ChatMessageChanged(saved.getId(), ChatMessageChangeType.CREATED));
    }

    /**
     * 질문 후 나가기로 자동 완료됐고 상대 참여자의 방 알림이 켜져 있을 때만 상대 한 명에게 AUTO_COMPLETED를 발행한다
     */
    private void publishAutoCompletedIfNeeded(ChatLeaveExchangeResult exchangeResult, ChatParticipant counterpart,
                                              LeaveChatRoomCommand command) {
        if (exchangeResult.action() != ChatLeaveExchangeAction.EXCHANGE_COMPLETED) {
            return;
        }
        if (!counterpart.isNotificationEnabled()) {
            return;
        }
        eventPublisher.publishEvent(new NotificationRequested(
                NotificationType.AUTO_COMPLETED,
                List.of(counterpart.getMemberId()),
                command.memberId(),
                new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, command.chatRoomId()),
                null, null, null));
    }
}
