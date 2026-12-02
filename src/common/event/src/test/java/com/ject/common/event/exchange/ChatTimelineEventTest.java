package com.ject.common.event.exchange;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("204-chat-card-system-message-realtime-publish")
class ChatTimelineEventTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-01T01:00:00Z");

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-4")
    @DisplayName("다중 출력 이벤트는 전달받은 ID 목록을 방어 복사한다")
    void multiOutputEvents_defensivelyCopyIdentifiers() {
        List<Long> rejectedAppointmentIds = new ArrayList<>(List.of(21L, 22L));
        List<Long> relatedPostIds = new ArrayList<>(List.of(31L, 32L));

        AppointmentConfirmed confirmed = new AppointmentConfirmed(
                11L, 12L, rejectedAppointmentIds, relatedPostIds, OCCURRED_AT);
        AppointmentCanceled canceled = new AppointmentCanceled(
                11L, 12L, relatedPostIds, AppointmentCancellationSource.DIRECT, OCCURRED_AT);
        ExchangeTimelineCompleted completed = new ExchangeTimelineCompleted(
                11L, 12L, relatedPostIds, false, OCCURRED_AT);
        rejectedAppointmentIds.add(23L);
        relatedPostIds.add(33L);

        assertEquals(List.of(21L, 22L), confirmed.autoRejectedAppointmentIds());
        assertEquals(List.of(31L, 32L), confirmed.relatedPostIds());
        assertEquals(List.of(31L, 32L), canceled.relatedPostIds());
        assertEquals(List.of(31L, 32L), completed.relatedPostIds());
        assertThrows(UnsupportedOperationException.class, () -> confirmed.relatedPostIds().add(34L));
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-1")
    @DisplayName("의미 이벤트는 aggregate ID와 발생 시각의 null을 허용하지 않는다")
    void semanticEvents_rejectMissingRequiredValues() {
        assertThrows(NullPointerException.class, () -> new AppointmentProposed(null, 12L, OCCURRED_AT));
        assertThrows(NullPointerException.class, () -> new AppointmentProposed(11L, null, OCCURRED_AT));
        assertThrows(NullPointerException.class, () -> new AppointmentProposalResolved(
                11L, 12L, null, OCCURRED_AT));
        assertThrows(NullPointerException.class, () -> new AppointmentCanceled(
                11L, 12L, List.of(), null, OCCURRED_AT));
        assertThrows(NullPointerException.class, () -> new ExchangeNewItemUpdated(12L, null));
    }
}
