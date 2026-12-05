package com.ject.exchange.domain.domain.history;

/**
 * 교환 내역 목록용 첨부 제품 조회 모델. 첨부 순서 그대로이며, exchange의 offerType에 따라 한 쪽만 채워진다
 * (G-04-1, AC-5)
 *
 * @param sourcePostId POST 방식일 때 원본 게시글 ID. NEW면 null
 * @param name         NEW 방식일 때 제품명. POST면 null
 */
public record ExchangeHistoryOfferedItem(Long sourcePostId, String name) {
}
