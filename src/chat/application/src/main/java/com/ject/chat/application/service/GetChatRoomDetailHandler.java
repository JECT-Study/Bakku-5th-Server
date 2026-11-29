package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatAppointmentState;
import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;
import com.ject.chat.application.dto.CounterpartDetail;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetChatRoomDetailHandler implements QueryHandler<GetChatRoomDetailQuery, ChatRoomDetailResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberPort chatMemberPort;
    private final ChatExchangePort chatExchangePort;
    private final ChatRoomMessageAccessPolicy chatRoomMessageAccessPolicy;

    @Override
    @Transactional(readOnly = true)
    public ChatRoomDetailResult handle(GetChatRoomDetailQuery query) {
        ChatRoom chatRoom = chatRoomRepository.findById(query.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        ChatParticipant viewer = chatRoom.currentParticipantOf(query.viewerId());
        ChatParticipant counterpart = chatRoom.counterpartOf(query.viewerId());

        ChatMemberInfo counterpartInfo = chatMemberPort.getSummary(counterpart.getMemberId());
        ChatExchangeState exchangeState = chatExchangePort.getExchangeState(chatRoom.getExchangeId(), query.viewerId());

        // #169 상세와 CH-4 전송이 같은 접근 정책 Bean을 재사용해 판정이 어긋나지 않게 한다. 다른 상대와 교환
        // 완료는 이 정책에 없어 채팅 입력을 막지 않는다
        ChatInputDisabledReason reason = chatRoomMessageAccessPolicy
                .evaluate(viewer.getMemberId(), counterpart.getMemberId(), counterpart.hasLeft());
        ChatRoomAccessStatus status = reason == null ? ChatRoomAccessStatus.OPEN : ChatRoomAccessStatus.READ_ONLY;

        CounterpartDetail counterpartDetail = new CounterpartDetail(counterpartInfo.userId(), counterpartInfo.nickname(),
                counterpartInfo.completedCount(), counterpart.hasLeft());

        return new ChatRoomDetailResult(
                chatRoom.getId(),
                chatRoom.getExchangeId(),
                status,
                reason,
                counterpartDetail,
                viewer.isNotificationEnabled(),
                leaveImpactOf(exchangeState.appointmentState()),
                viewer.getLastReadMessageId()
        );
    }

    private static ChatRoomLeaveImpact leaveImpactOf(ChatAppointmentState appointmentState) {
        return switch (appointmentState) {
            case NONE -> ChatRoomLeaveImpact.NONE;
            case CONFIRMED -> ChatRoomLeaveImpact.UNILATERAL_CANCEL;
            case CONFIRMATION_OPENED -> ChatRoomLeaveImpact.COMPLETE_EXCHANGE;
        };
    }
}
