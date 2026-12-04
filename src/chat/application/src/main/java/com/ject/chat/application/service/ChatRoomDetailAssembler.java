package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatAppointmentState;
import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberUsageStatus;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;
import com.ject.chat.application.dto.CounterpartDetail;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * CH-2 채팅방 상세 조립 규칙을 {@link GetChatRoomDetailHandler}와 #277 상태 전달 조회가 함께 쓰도록 모은
 * 내부 구성 요소다. chat application 밖으로 공개하지 않는다
 */
@Service
@RequiredArgsConstructor
class ChatRoomDetailAssembler {

    private final ChatMemberPort chatMemberPort;
    private final ChatExchangePort chatExchangePort;
    private final ChatRoomMessageAccessPolicy chatRoomMessageAccessPolicy;

    ChatRoomDetailResult assemble(ChatRoom chatRoom, ChatParticipant viewer, ChatParticipant counterpart) {
        ChatMemberInfo counterpartInfo = chatMemberPort.getSummary(counterpart.getMemberId());
        ChatMemberUsageStatus memberUsageStatus = chatMemberPort.getUsageStatus(viewer.getMemberId());
        ChatExchangeState exchangeState =
                chatExchangePort.getExchangeState(chatRoom.getExchangeId(), viewer.getMemberId());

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
                viewer.getLastReadMessageId(),
                memberUsageStatus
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
