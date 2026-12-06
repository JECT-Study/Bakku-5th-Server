package com.ject.exchange.domain.domain.history;

/**
 * 교환 내역 목록 결과 필터 (G-04-1)
 */
public enum ExchangeHistoryFilter {
    /**
     * 완료 · 못 함 · 취소 모두
     */
    ALL,
    /**
     * 교환 완료만 (수동 완료 포함)
     */
    COMPLETED,
    /**
     * 못 만남 또는 취소만
     */
    NOT_MET_OR_CANCELED
}
