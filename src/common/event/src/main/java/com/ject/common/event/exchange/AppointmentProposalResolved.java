package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.Objects;

/**
 * 약속 제안이 확정 전에 철회·거절됨. chat이 커밋 뒤 기존 제안 카드를 MESSAGE_UPDATED로 갱신한다 (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 */
public record AppointmentProposalResolved(
        Long appointmentId,
        Long exchangeId,
        AppointmentProposalResolution resolution,
        Instant occurredAt
) {

    public AppointmentProposalResolved {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(resolution);
        Objects.requireNonNull(occurredAt);
    }
}
