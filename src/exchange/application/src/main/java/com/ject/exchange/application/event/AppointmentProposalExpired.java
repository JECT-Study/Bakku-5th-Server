package com.ject.exchange.application.event;

import java.time.Instant;
import java.util.Objects;

/**
 * 약속 제안이 만료됨. exchange application 내부 의미 이벤트이며 common-event를 쓰지 않는다. 자동 만료
 * 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다 (AC-8, E-10-1, #261)
 */
public record AppointmentProposalExpired(Long appointmentId, Long exchangeId, Instant occurredAt) {

    public AppointmentProposalExpired {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
    }
}
