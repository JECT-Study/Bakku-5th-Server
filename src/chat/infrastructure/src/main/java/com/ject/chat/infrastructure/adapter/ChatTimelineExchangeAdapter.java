package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatAppointmentExchange;
import com.ject.chat.application.port.ChatTimelineExchangePort;
import com.ject.exchange.application.contract.ChatTimelineExchangeQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * exchange BC의 {@code ChatTimelineExchangeQuery} 계약을 chat 전용 타입으로 변환해 호출한다 (#204, R1)
 */
@Component
@RequiredArgsConstructor
public class ChatTimelineExchangeAdapter implements ChatTimelineExchangePort {

    private final ChatTimelineExchangeQuery chatTimelineExchangeQuery;

    @Override
    public List<ChatAppointmentExchange> findAppointmentExchanges(Collection<Long> appointmentIds) {
        return chatTimelineExchangeQuery.findAppointmentExchangeIds(appointmentIds).stream()
                .map(mapping -> new ChatAppointmentExchange(mapping.appointmentId(), mapping.exchangeId()))
                .toList();
    }

    @Override
    public List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds) {
        return chatTimelineExchangeQuery.findExchangeIdsByOfferedPostIds(postIds);
    }
}
