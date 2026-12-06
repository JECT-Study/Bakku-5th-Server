package com.ject.exchange.application.dto.dto;

/**
 * 교환 내역 목록 항목의 결과 분류 (G-04-1)
 */
public enum ExchangeHistoryResult {
    /**
     * 교환 완료 (수동 완료 포함)
     */
    COMPLETED,
    /**
     * 못 만남 또는 취소
     */
    NOT_MET_OR_CANCELED
}
