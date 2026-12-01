package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.Objects;

/**
 * 약속 제안. chat이 커밋 뒤 APPOINTMENT_PROPOSAL 카드를 생성한다 (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 */
public record AppointmentProposed(Long appointmentId, Long exchangeId, Instant occurredAt) {

    public AppointmentProposed {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
    }
}
