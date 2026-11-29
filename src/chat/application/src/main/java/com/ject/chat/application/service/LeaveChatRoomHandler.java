package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.chat.application.dto.LeaveChatRoomResult;
import com.ject.chat.application.dto.command.LeaveChatRoomCommand;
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
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LeaveChatRoomHandler implements CommandHandler<LeaveChatRoomCommand, LeaveChatRoomResult> {

    private static final String COUNTERPART_LEFT_TEXT = "상대가 대화방을 나갔어요";
    private static final String OTHER_EXCHANGE_COMPLETED_TEXT = "다른 분과 교환이 완료됐어요";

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

        if (exchangeResult.action() == ChatLeaveExchangeAction.EXCHANGE_COMPLETED) {
            saveOtherRoomMessages(command.chatRoomId(), exchangeResult.completedPostIds());
        }
        saveCounterpartLeftMessage(command.chatRoomId());
        chatRoomRepository.save(leftRoom);
        publishAutoCompletedIfNeeded(exchangeResult, counterpart, command);

        boolean appointmentCanceled = exchangeResult.action() == ChatLeaveExchangeAction.APPOINTMENT_CANCELED;
        return new LeaveChatRoomResult(command.chatRoomId(), appointmentCanceled, false);
    }

    /**
     * 자동 완료형 처리의 대상·선택 첨부 게시글에 연결된 다른 채팅방에 안내 메시지를 저장한다. 현재 나간 방은 제외하고
     * 방 ID 기준으로 중복을 제거한다
     */
    private void saveOtherRoomMessages(Long leavingRoomId, List<Long> completedPostIds) {
        if (completedPostIds.isEmpty()) {
            return;
        }
        List<ChatRoom> rooms = chatRoomRepository.findAllByPostIdIn(completedPostIds);
        Set<Long> otherRoomIds = new LinkedHashSet<>();
        for (ChatRoom room : rooms) {
            if (!room.getId().equals(leavingRoomId)) {
                otherRoomIds.add(room.getId());
            }
        }
        for (Long otherRoomId : otherRoomIds) {
            chatMessageRepository.save(ChatMessage.createSystem(otherRoomId,
                    new SystemContent(SystemMessageCode.OTHER_EXCHANGE_COMPLETED, OTHER_EXCHANGE_COMPLETED_TEXT,
                            null, null)));
        }
    }

    private void saveCounterpartLeftMessage(Long chatRoomId) {
        chatMessageRepository.save(ChatMessage.createSystem(chatRoomId,
                new SystemContent(SystemMessageCode.COUNTERPART_LEFT, COUNTERPART_LEFT_TEXT, null, null)));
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
