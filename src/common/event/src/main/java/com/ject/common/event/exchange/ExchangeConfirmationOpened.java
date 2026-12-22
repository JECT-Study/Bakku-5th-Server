package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.Objects;

/**
 * 교환 확인 질문 개시. chat이 커밋 뒤 교환 확인 질문 카드를 생성한다 (#330).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 */
public record ExchangeConfirmationOpened(Long appointmentId, Long exchangeId, Instant occurredAt) {

    public ExchangeConfirmationOpened {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
    }
}
