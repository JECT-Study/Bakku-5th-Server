package com.ject.exchange.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.exchange.application.dto.dto.ExchangeHistoryPageResult;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;
import lombok.Builder;

/**
 * 로그인 회원의 교환 내역 목록 조회 (G-04-1)
 *
 * @param viewerId 조회자 회원 ID
 * @param filter   결과 필터
 * @param cursor   이전 응답의 nextCursor. 첫 페이지면 null
 * @param size     페이지 크기 (1~20)
 */
public record GetExchangeHistoryQuery(
        Long viewerId,
        ExchangeHistoryFilter filter,
        String cursor,
        int size
) implements Query<ExchangeHistoryPageResult> {

    @Builder
    public GetExchangeHistoryQuery {
    }
}
