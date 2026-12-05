package com.ject.exchange.domain.domain.history;

import com.ject.exchange.domain.domain.exchange.OfferType;

import java.time.Instant;
import java.util.List;

/**
 * 교환 내역 목록 한 건의 조회 모델. exchange/appointment 자체 정보만 담고, 상대 닉네임 · 채팅방 같은
 * 다른 BC 정보는 application이 조립한다. 제품명 조립(AC-5)에 필요한 대상 게시글 · 첨부 방식 · 첨부 제품은
 * 여기서 함께 담는다 (G-04-1)
 *
 * @param exchangeId    교환 ID
 * @param postId        요청한 교환글(대상 게시글) ID
 * @param offerType     첨부 방식. POST면 offeredItems의 sourcePostId, NEW면 name을 쓴다
 * @param offeredItems  첨부 제품 (순서 보존)
 * @param requestUserId 요청자 회원 ID
 * @param ownerId       게시자 회원 ID
 * @param completed     결과 분류. true면 교환 완료, false면 못 만남 · 취소
 * @param resolvedAt    결과 확정 시각 (완료는 Exchange.completedAt, 못 함 · 취소는 대표 약속의 resolvedAt)
 * @param autoCompleted 자동 완료 여부. completed가 false면 항상 false
 */
public record ExchangeHistory(Long exchangeId, Long postId, OfferType offerType,
                              List<ExchangeHistoryOfferedItem> offeredItems, Long requestUserId, Long ownerId,
                              boolean completed, Instant resolvedAt, boolean autoCompleted) {
}
