package com.ject.exchange.application.service.query;

import com.ject.exchange.application.dto.dto.ManualCompletionCandidateResult;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.dto.dto.UserInfo;
import com.ject.exchange.application.dto.query.GetManualCompletionCandidatesQuery;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.exchange.OfferedItem;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
class GetManualCompletionCandidatesHandlerTest {

    private static final Long POST_ID = 100L;
    private static final Long OWNER_ID = 20L;
    private static final Long REQUESTER_ID = 10L;
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T00:00:00Z");

    private FakeExchangeRepository exchangeRepository;
    private FakePostPort postPort;
    private FakeUserPort userPort;
    private FakeChatRoomPort chatRoomPort;
    private GetManualCompletionCandidatesHandler handler;

    @BeforeEach
    void setUp() {
        exchangeRepository = new FakeExchangeRepository();
        postPort = new FakePostPort();
        userPort = new FakeUserPort();
        chatRoomPort = new FakeChatRoomPort();
        handler = new GetManualCompletionCandidatesHandler(exchangeRepository, postPort, userPort, chatRoomPort);
        postPort.register(new PostInfo(POST_ID, "내 게시글", "target.jpg", OWNER_ID, PostInfo.Status.AVAILABLE));
    }

    @Test
    @DisplayName("요청자가 방에 남아 있는 활성 교환만 닉네임과 첨부 제품을 포함해 반환한다")
    void handle_activeAndRequesterPresent_returnsCandidate() {
        Exchange exchange = exchange(1L, REQUESTER_ID, ExchangeStatus.ACTIVE, 200L);
        exchangeRepository.preload(exchange);
        postPort.register(new PostInfo(200L, "상대 제품", "offered.jpg", REQUESTER_ID,
                PostInfo.Status.AVAILABLE));
        userPort.register(new UserInfo(REQUESTER_ID, "상대닉네임", 3));
        chatRoomPort.registerParticipants(exchange.getId(), 500L, OWNER_ID, REQUESTER_ID);

        List<ManualCompletionCandidateResult> results = handler.handle(query(OWNER_ID));

        assertEquals(1, results.size());
        ManualCompletionCandidateResult result = results.get(0);
        assertEquals(1L, result.exchangeId());
        assertEquals(REQUESTER_ID, result.requesterId());
        assertEquals("상대닉네임", result.requesterNickname());
        assertEquals(200L, result.offeredItems().get(0).post().id());
    }

    @Test
    @DisplayName("요청자가 방을 나갔으면 알림 설정과 무관하게 후보에서 제외한다")
    void handle_requesterAbsent_excludesCandidate() {
        Exchange exchange = exchange(1L, REQUESTER_ID, ExchangeStatus.ACTIVE, 200L);
        exchangeRepository.preload(exchange);
        chatRoomPort.registerParticipants(exchange.getId(), 500L, OWNER_ID);

        assertTrue(handler.handle(query(OWNER_ID)).isEmpty());
    }

    @Test
    @DisplayName("유효한 교환 요청이 없으면 빈 후보 목록을 반환한다")
    void handle_noActiveExchange_returnsEmptyList() {
        assertTrue(handler.handle(query(OWNER_ID)).isEmpty());
    }

    @Test
    @DisplayName("게시글 작성자가 아니면 후보 조회를 거부한다")
    void handle_notOwner_throwsNotPostOwner() {
        ExchangeException exception = assertThrows(ExchangeException.class, () -> handler.handle(query(999L)));

        assertEquals(ExchangeErrorCode.NOT_POST_OWNER, exception.getErrorCode());
    }

    private static GetManualCompletionCandidatesQuery query(Long viewerId) {
        return new GetManualCompletionCandidatesQuery(POST_ID, viewerId);
    }

    private static Exchange exchange(Long id, Long requesterId, ExchangeStatus status, Long offeredPostId) {
        return Exchange.of(id, POST_ID, requesterId, OWNER_ID, OfferType.POST,
                List.of(OfferedItem.of(id * 10, offeredPostId, null, null, null, 0, List.of())),
                status, status == ExchangeStatus.COMPLETED ? CREATED_AT.plusSeconds(60) : null,
                CREATED_AT.plusSeconds(id), CREATED_AT.plusSeconds(id));
    }
}
