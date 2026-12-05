package com.ject.exchange.domain.domain.appointment;

import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
class AppointmentPostCleanupCancelTest {

    private static final Instant CANCELED_AT = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-02T01:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant CREATED_AT = Instant.parse("2026-11-30T03:00:00Z");
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PROPOSED", "CONFIRMED"})
    @DisplayName("PROPOSED와 CONFIRMED는 게시글 정리로 취소 회원·임박 기록 없이 CANCELED가 된다")
    void cancelForPostCleanup_activeStatus_cancelsWithoutMemberPenalty(AppointmentStatus status) {
        Appointment original = appointmentIn(status);

        Appointment canceled = original.cancelForPostCleanup(CANCELED_AT);

        assertEquals(AppointmentStatus.CANCELED, canceled.getStatus());
        assertEquals(CANCELED_AT, canceled.getResolvedAt());
        assertNull(canceled.getCanceledByUserId());
        assertEquals(Boolean.FALSE, canceled.getCancelImminent());
        assertEquals(status, original.getStatus());
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"PROPOSED", "CONFIRMED"})
    @DisplayName("진행 중이 아닌 약속을 게시글 정리로 다시 취소하면 EXCHANGE_109다")
    void cancelForPostCleanup_finishedStatus_throwsInvalidStatus(AppointmentStatus status) {
        Appointment appointment = appointmentIn(status);

        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> appointment.cancelForPostCleanup(CANCELED_AT));

        assertEquals(ExchangeErrorCode.INVALID_APPOINTMENT_STATUS, exception.getErrorCode());
        assertEquals(status, appointment.getStatus());
    }

    @Test
    @DisplayName("교환 확인이 열린 뒤여도 게시글 정리로 확정 약속을 취소한다")
    void cancelForPostCleanup_afterConfirmationOpen_cancels() {
        Appointment canceled = appointmentIn(AppointmentStatus.CONFIRMED)
                .cancelForPostCleanup(CANCELED_AT);

        assertEquals(AppointmentStatus.CANCELED, canceled.getStatus());
    }

    private static Appointment appointmentIn(AppointmentStatus status) {
        return Appointment.of(3L, 1L, 100L, 200L, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(31L)), null, 30, 30,
                status == AppointmentStatus.PROPOSED ? null : CONFIRMED_AT,
                null, List.of(), CREATED_AT, CREATED_AT, null, null);
    }
}
