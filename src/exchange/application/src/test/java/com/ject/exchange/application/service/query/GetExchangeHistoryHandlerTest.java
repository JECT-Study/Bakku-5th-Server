package com.ject.exchange.application.service.query;

import com.ject.exchange.application.dto.dto.ChatRoomInfo;
import com.ject.exchange.application.dto.dto.ExchangeHistoryPageResult;
import com.ject.exchange.application.dto.dto.ExchangeHistoryResult;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.dto.dto.UserInfo;
import com.ject.exchange.application.dto.query.GetExchangeHistoryQuery;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.history.ExchangeHistory;
import com.ject.exchange.domain.domain.history.ExchangeHistoryCursor;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;
import com.ject.exchange.domain.domain.history.ExchangeHistoryOfferedItem;
import com.ject.exchange.domain.repository.ExchangeHistoryRepository;
import com.ject.exchange.domain.repository.ExchangeHistoryTerminalAppointmentRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("286-exchange-history-list")
class GetExchangeHistoryHandlerTest {

    private static final Long VIEWER_ID = 100L;
    private static final Long COUNTERPART_ID = 200L;
    private static final Instant COMPLETED_AT = Instant.parse("2026-12-05T01:00:00Z");

    @Test
    @Tag("AC:286-exchange-history-list:AC-1")
    @Tag("AC:286-exchange-history-list:AC-5")
    @Tag("AC:286-exchange-history-list:AC-8")
    void handle_requesterCompletedExchange_assemblesProductsCounterpartAndActiveChatRoom() {
        // given
        FakeHistoryRepository historyRepository = new FakeHistoryRepository(List.of(history(
                1L, 10L, OfferType.POST, List.of(new ExchangeHistoryOfferedItem(21L, null),
                        new ExchangeHistoryOfferedItem(22L, null)), VIEWER_ID, COUNTERPART_ID,
                true, COMPLETED_AT, false)));
        FakePostPort postPort = new FakePostPort();
        postPort.register(post(10L, "받을 키보드", COUNTERPART_ID));
        postPort.register(post(21L, "내 마우스", VIEWER_ID));
        postPort.register(post(22L, "내 패드", VIEWER_ID));
        FakeUserPort userPort = new FakeUserPort();
        userPort.register(new UserInfo(COUNTERPART_ID, "상대방", 3));
        FakeChatRoomPort chatRoomPort = new FakeChatRoomPort(Map.of(1L,
                new ChatRoomInfo(1L, 300L, ChatRoomInfo.Status.ACTIVE)));
        GetExchangeHistoryHandler handler = new GetExchangeHistoryHandler(historyRepository,
                new FakeTerminalAppointmentRepository(), postPort, userPort, chatRoomPort);

        // when
        ExchangeHistoryPageResult result = handler.handle(new GetExchangeHistoryQuery(
                VIEWER_ID, ExchangeHistoryFilter.COMPLETED, null, 20));

        // then
        assertEquals(1, result.items().size());
        assertEquals(List.of("내 마우스", "내 패드"), result.items().get(0).myItemNames());
        assertEquals("받을 키보드", result.items().get(0).counterpartItemName());
        assertEquals(COUNTERPART_ID, result.items().get(0).counterpartMemberId());
        assertEquals("상대방", result.items().get(0).counterpartNickname());
        assertEquals(300L, result.items().get(0).chatRoomId());
        assertEquals(true, result.items().get(0).chatRoomAvailable());
        assertEquals(ExchangeHistoryResult.COMPLETED, result.items().get(0).result());
        assertEquals(List.of(List.of(10L, 21L, 22L)), postPort.lookupRequests());
        assertEquals(List.of(List.of(VIEWER_ID, COUNTERPART_ID)), userPort.requestedIds());
        assertEquals(List.of(1L), chatRoomPort.requestedExchangeIds());
    }

    @Test
    @Tag("AC:286-exchange-history-list:AC-2")
    @Tag("AC:286-exchange-history-list:AC-3")
    @Tag("AC:286-exchange-history-list:AC-5")
    void handle_ownerViewsAutomaticCompletionAndLeftChatRoom_marksAvailabilityAndWithdrawalName() {
        // given
        FakeHistoryRepository historyRepository = new FakeHistoryRepository(List.of(history(
                2L, 11L, OfferType.NEW, List.of(new ExchangeHistoryOfferedItem(null, "상대의 새 제품")),
                COUNTERPART_ID, VIEWER_ID, true, COMPLETED_AT, true)));
        FakePostPort postPort = new FakePostPort();
        postPort.register(post(11L, "내 피규어", VIEWER_ID));
        FakeUserPort userPort = new FakeUserPort();
        FakeChatRoomPort chatRoomPort = new FakeChatRoomPort(Map.of(2L,
                new ChatRoomInfo(2L, null, ChatRoomInfo.Status.LEFT)));
        GetExchangeHistoryHandler handler = new GetExchangeHistoryHandler(historyRepository,
                new FakeTerminalAppointmentRepository(), postPort, userPort, chatRoomPort);

        // when
        ExchangeHistoryPageResult result = handler.handle(new GetExchangeHistoryQuery(
                VIEWER_ID, ExchangeHistoryFilter.ALL, null, 20));

        // then
        assertEquals(List.of("내 피규어"), result.items().get(0).myItemNames());
        assertEquals("상대의 새 제품", result.items().get(0).counterpartItemName());
        assertEquals(COUNTERPART_ID, result.items().get(0).counterpartMemberId());
        assertEquals("탈퇴한 사용자", result.items().get(0).counterpartNickname());
        assertEquals(null, result.items().get(0).chatRoomId());
        assertEquals(false, result.items().get(0).chatRoomAvailable());
        assertEquals(true, result.items().get(0).autoCompleted());
    }

    @Test
    @Tag("AC:286-exchange-history-list:AC-6")
    @Tag("AC:286-exchange-history-list:AC-7")
    void handle_emptyPage_preservesCursorFilterAndReturnsTerminalPage() {
        // given
        FakeHistoryRepository historyRepository = new FakeHistoryRepository(List.of());
        GetExchangeHistoryHandler handler = new GetExchangeHistoryHandler(historyRepository,
                new FakeTerminalAppointmentRepository(), new FakePostPort(), new FakeUserPort(),
                new FakeChatRoomPort(Map.of()));
        // when
        ExchangeHistoryPageResult result = handler.handle(new GetExchangeHistoryQuery(
                VIEWER_ID, ExchangeHistoryFilter.NOT_MET_OR_CANCELED, null, 20));

        // then
        assertEquals(List.of(), result.items());
        assertEquals(null, result.nextCursor());
        assertEquals(false, result.hasNext());
        assertEquals(ExchangeHistoryFilter.NOT_MET_OR_CANCELED, historyRepository.filter());
        assertEquals(null, historyRepository.cursor());
        assertEquals(20, historyRepository.size());
    }

    @Test
    @Tag("AC:286-exchange-history-list:AC-6")
    void cursor_roundTrip_preservesResolvedAtPrecision() {
        Instant resolvedAt = Instant.parse("2026-12-05T01:00:00.123456789Z");

        ExchangeHistoryCursor decoded = ExchangeHistoryCursor.decode(
                ExchangeHistoryCursor.of(resolvedAt, 10L).encode());

        assertEquals(new ExchangeHistoryCursor(resolvedAt, 10L), decoded);
    }

    private static ExchangeHistory history(Long exchangeId, Long postId, OfferType offerType,
                                            List<ExchangeHistoryOfferedItem> offeredItems, Long requestUserId,
                                            Long ownerId, boolean completed, Instant resolvedAt, boolean autoCompleted) {
        return new ExchangeHistory(exchangeId, postId, offerType, offeredItems, requestUserId, ownerId,
                completed, resolvedAt, autoCompleted);
    }

    private static PostInfo post(Long id, String title, Long ownerId) {
        return new PostInfo(id, title, null, ownerId, PostInfo.Status.COMPLETED);
    }

    private static class FakeHistoryRepository implements ExchangeHistoryRepository {
        private final List<ExchangeHistory> histories;
        private ExchangeHistoryFilter filter;
        private ExchangeHistoryCursor cursor;
        private int size;

        private FakeHistoryRepository(List<ExchangeHistory> histories) {
            this.histories = histories;
        }

        @Override
        public List<ExchangeHistory> findPage(Long viewerId, ExchangeHistoryFilter filter,
                                              ExchangeHistoryCursor cursor, int size) {
            this.filter = filter;
            this.cursor = cursor;
            this.size = size;
            return histories;
        }

        ExchangeHistoryFilter filter() { return filter; }
        ExchangeHistoryCursor cursor() { return cursor; }
        int size() { return size; }
    }

    private static class FakeTerminalAppointmentRepository implements ExchangeHistoryTerminalAppointmentRepository {
        @Override
        public Map<Long, List<Appointment>> findTerminalAppointmentsByExchangeIdIn(Collection<Long> exchangeIds) {
            return Map.of();
        }
    }

    private static class FakeChatRoomPort implements ChatRoomPort {
        private final Map<Long, ChatRoomInfo> links;
        private List<Long> requestedExchangeIds = List.of();

        private FakeChatRoomPort(Map<Long, ChatRoomInfo> links) {
            this.links = links;
        }

        @Override
        public Map<Long, ChatRoomInfo> findAllLinksByExchangeIds(Collection<Long> exchangeIds, Long memberId) {
            requestedExchangeIds = List.copyOf(exchangeIds);
            return links;
        }

        List<Long> requestedExchangeIds() { return requestedExchangeIds; }
        @Override public ChatRoomInfo lockAndFind(Long postId, Long requesterId) { throw new UnsupportedOperationException(); }
        @Override public Long create(Long exchangeId, Long postId, Long requesterId, Long ownerId) { throw new UnsupportedOperationException(); }
        @Override public java.util.Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return java.util.Optional.empty(); }
    }
}
