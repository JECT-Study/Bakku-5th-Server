package com.ject.exchange.domain.domain.exchange;

import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
class ExchangeManualCompletionTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-12-03T01:00:00Z");

    @Test
    @DisplayName("게시글 작성자가 활성 교환을 수동 완료하면 완료 상태와 시각을 기록한다")
    void completeManually_ownerAndActive_completesExchange() {
        Exchange exchange = activeExchange();

        Exchange completed = exchange.completeManually(20L, COMPLETED_AT);

        assertEquals(ExchangeStatus.COMPLETED, completed.getStatus());
        assertEquals(COMPLETED_AT, completed.getCompletedAt());
        assertEquals(exchange.getOfferedItems(), completed.getOfferedItems());
    }

    @Test
    @DisplayName("게시글 작성자가 아니면 수동 완료를 거부한다")
    void completeManually_notOwner_throwsNotPostOwner() {
        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> activeExchange().completeManually(30L, COMPLETED_AT));

        assertEquals(ExchangeErrorCode.NOT_POST_OWNER, exception.getErrorCode());
    }

    @Test
    @DisplayName("같은 교환의 수동 완료를 재요청하면 상태를 다시 변경하지 않는다")
    void completeManually_alreadyCompleted_returnsSameExchange() {
        Exchange completed = activeExchange().complete(COMPLETED_AT);

        Exchange retried = completed.completeManually(20L, COMPLETED_AT.plusSeconds(60));

        assertSame(completed, retried);
    }

    private static Exchange activeExchange() {
        return Exchange.of(1L, 100L, 10L, 20L, OfferType.POST,
                List.of(OfferedItem.of(11L, 200L, null, null, null, 0, List.of())),
                ExchangeStatus.ACTIVE, null, CREATED_AT, CREATED_AT);
    }
}
