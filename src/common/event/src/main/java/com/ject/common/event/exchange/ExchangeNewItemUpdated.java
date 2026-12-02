package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.Objects;

/**
 * 새로 작성한 교환 제품 수정. chat이 커밋 뒤 해당 방에 NEW_ITEM_UPDATED 시스템 메시지를 생성한다 (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 */
public record ExchangeNewItemUpdated(Long exchangeId, Instant occurredAt) {

    public ExchangeNewItemUpdated {
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
    }
}
