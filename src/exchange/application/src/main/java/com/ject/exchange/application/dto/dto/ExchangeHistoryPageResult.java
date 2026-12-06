package com.ject.exchange.application.dto.dto;

import java.util.List;

/**
 * 교환 내역 목록 페이지 (G-04-1, AC-6, AC-7)
 *
 * @param items      이 페이지의 항목
 * @param nextCursor 다음 페이지 cursor. 없으면 null
 * @param hasNext    다음 페이지 존재 여부
 */
public record ExchangeHistoryPageResult(List<ExchangeHistoryItemResult> items, String nextCursor, boolean hasNext) {}
