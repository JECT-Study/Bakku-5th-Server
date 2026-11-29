package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatAppointmentState;
import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.exchange.application.contract.ChatRoomAppointmentState;
import com.ject.exchange.application.contract.ChatRoomExchangeQuery;
import com.ject.exchange.application.contract.ChatRoomExchangeState;
import com.ject.exchange.application.contract.ChatRoomLeaveAction;
import com.ject.exchange.application.contract.ChatRoomLeaveCommand;
import com.ject.exchange.application.contract.ChatRoomLeaveResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * exchange BC의 교환 · 약속 상태 · 나가기 재판정 계약을 chat 전용 타입으로 변환해 호출한다
 */
@Component
@RequiredArgsConstructor
public class ChatExchangeAdapter implements ChatExchangePort {

    private final ChatRoomExchangeQuery chatRoomExchangeQuery;
    private final ChatRoomLeaveCommand chatRoomLeaveCommand;

    @Override
    public ChatExchangeState getExchangeState(Long exchangeId, Long viewerId) {
        ChatRoomExchangeState state = chatRoomExchangeQuery.getChatRoomState(exchangeId, viewerId);
        return new ChatExchangeState(state.otherExchangeCompleted(), toAppointmentState(state.appointmentState()));
    }

    @Override
    public ChatLeaveExchangeResult leave(Long exchangeId, Long leavingMemberId) {
        ChatRoomLeaveResult result = chatRoomLeaveCommand.leave(exchangeId, leavingMemberId);
        return new ChatLeaveExchangeResult(toLeaveAction(result.action()), result.completedPostIds());
    }

    private static ChatAppointmentState toAppointmentState(ChatRoomAppointmentState appointmentState) {
        return switch (appointmentState) {
            case NONE -> ChatAppointmentState.NONE;
            case CONFIRMED -> ChatAppointmentState.CONFIRMED;
            case CONFIRMATION_OPENED -> ChatAppointmentState.CONFIRMATION_OPENED;
        };
    }

    private static ChatLeaveExchangeAction toLeaveAction(ChatRoomLeaveAction action) {
        return switch (action) {
            case NONE -> ChatLeaveExchangeAction.NONE;
            case APPOINTMENT_CANCELED -> ChatLeaveExchangeAction.APPOINTMENT_CANCELED;
            case EXCHANGE_COMPLETED -> ChatLeaveExchangeAction.EXCHANGE_COMPLETED;
        };
    }
}
