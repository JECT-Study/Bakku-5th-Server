package com.ject.exchange.domain.repository;

import com.ject.exchange.domain.domain.history.ExchangeHistory;
import com.ject.exchange.domain.domain.history.ExchangeHistoryCursor;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;

import java.util.List;

/**
 * 교환 내역 목록 조회 전용 Repository. {@link ExchangeRepository}에 추가하면 쓰기 흐름의 기존 테스트
 * Fake까지 모두 고쳐야 해서 별도 계약으로 둔다 (G-04-1)
 */
public interface ExchangeHistoryRepository {

    /**
     * 조회자가 참여자(요청자 또는 게시자)인 교환 내역 후보를 필터 · 정렬 · keyset cursor로 한 번에 조회한다.
     * 결과는 resolvedAt 내림차순, 동률은 exchangeId 내림차순이다 (AC-1~AC-4, AC-6, AC-8)
     *
     * @param viewerId 조회자 회원 ID
     * @param filter   결과 필터
     * @param cursor   이전 페이지 마지막 항목의 cursor. 첫 페이지면 null
     * @param size     가져올 최대 건수 (응답 page size와 같음)
     */
    List<ExchangeHistory> findPage(Long viewerId, ExchangeHistoryFilter filter, ExchangeHistoryCursor cursor, int size);
}
