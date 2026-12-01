package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 확정 약속 취소. chat이 커밋 뒤 APPOINTMENT_CANCELED 시스템 메시지를 생성하고, 예약이 풀린 다른 방이 있으면
 * APPOINTMENT_REOPENED 안내도 생성한다 (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 *
 * @param relatedPostIds 이 교환에 걸린 글 id (대상 글과 첨부 글, 중복 없음)
 */
public record AppointmentCanceled(
        Long appointmentId,
        Long exchangeId,
        List<Long> relatedPostIds,
        AppointmentCancellationSource source,
        Instant occurredAt
) {

    public AppointmentCanceled {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(source);
        Objects.requireNonNull(occurredAt);
        relatedPostIds = List.copyOf(relatedPostIds);
    }
}
