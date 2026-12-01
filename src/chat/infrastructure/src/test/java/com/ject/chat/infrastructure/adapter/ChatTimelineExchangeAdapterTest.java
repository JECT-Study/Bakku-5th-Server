package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatAppointmentExchange;
import com.ject.exchange.application.contract.AppointmentExchangeId;
import com.ject.exchange.application.contract.ChatTimelineExchangeQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("204-chat-card-system-message-realtime-publish")
class ChatTimelineExchangeAdapterTest {

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-7")
    @DisplayName("약속과 교환 ID 관계를 손실 없이 chat 타입으로 변환한다")
    void findAppointmentExchanges_mapsEveryRelationship() {
        ChatTimelineExchangeQuery query = new StubChatTimelineExchangeQuery(
                List.of(new AppointmentExchangeId(31L, 41L), new AppointmentExchangeId(32L, 42L)),
                List.of());
        ChatTimelineExchangeAdapter adapter = new ChatTimelineExchangeAdapter(query);

        List<ChatAppointmentExchange> result = adapter.findAppointmentExchanges(List.of(31L, 32L));

        assertEquals(List.of(
                new ChatAppointmentExchange(31L, 41L),
                new ChatAppointmentExchange(32L, 42L)), result);
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-7")
    @DisplayName("첨부 글 역조회 결과의 교환 ID를 그대로 전달한다")
    void findExchangeIdsByOfferedPostIds_preservesDistinctExchangeIds() {
        ChatTimelineExchangeQuery query = new StubChatTimelineExchangeQuery(List.of(), List.of(41L, 42L));
        ChatTimelineExchangeAdapter adapter = new ChatTimelineExchangeAdapter(query);

        List<Long> result = adapter.findExchangeIdsByOfferedPostIds(List.of(10L, 20L));

        assertEquals(List.of(41L, 42L), result);
    }

    private record StubChatTimelineExchangeQuery(
            List<AppointmentExchangeId> appointmentExchangeIds,
            List<Long> exchangeIds
    ) implements ChatTimelineExchangeQuery {

        @Override
        public List<AppointmentExchangeId> findAppointmentExchangeIds(Collection<Long> appointmentIds) {
            return appointmentExchangeIds;
        }

        @Override
        public List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds) {
            return exchangeIds;
        }
    }
}
