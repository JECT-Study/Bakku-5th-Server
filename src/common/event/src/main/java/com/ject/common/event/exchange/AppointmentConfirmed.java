package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 약속 확정. chat이 커밋 뒤 기존 제안 카드를 갱신하고 APPOINTMENT_CONFIRMED 카드를 생성한다. 다른 방에서
 * 자동 거절된 제안이 있으면 그 방의 제안 카드도 함께 갱신하고 예약 선점 안내를 생성한다 (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 *
 * @param autoRejectedAppointmentIds 이 확정으로 함께 자동 거절된 다른 방 제안 약속 id (중복 없음)
 * @param relatedPostIds             이 교환에 걸린 글 id (대상 글과 첨부 글, 중복 없음)
 */
public record AppointmentConfirmed(
        Long appointmentId,
        Long exchangeId,
        List<Long> autoRejectedAppointmentIds,
        List<Long> relatedPostIds,
        Instant occurredAt
) {

    public AppointmentConfirmed {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
        autoRejectedAppointmentIds = List.copyOf(autoRejectedAppointmentIds);
        relatedPostIds = List.copyOf(relatedPostIds);
    }
}
