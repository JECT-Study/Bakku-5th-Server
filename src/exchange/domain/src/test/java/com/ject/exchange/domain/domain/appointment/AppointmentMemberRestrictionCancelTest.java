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

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppointmentMemberRestrictionCancelTest {

    private static final Long APPOINTMENT_ID = 3L;
    private static final Long EXCHANGE_ID = 1L;
    private static final Long PROPOSER_ID = 100L;
    private static final Long RECEIVER_ID = 200L;
    private static final Long OTHER_MEMBER_ID = 300L;
    private static final Instant CONFIRMED_AT = Instant.parse("2026-12-05T03:00:00Z");
    private static final Instant SCHEDULED_AT = CONFIRMED_AT.plus(Duration.ofMinutes(10));
    private static final Instant RESTRICTED_AT = SCHEDULED_AT.plus(Duration.ofHours(1));
    private static final Instant CREATED_AT = Instant.parse("2026-12-04T03:00:00Z");
    private static final Place PLACE = new Place(
            "홍대입구역 3번 출구 앞 편의점", "서울 마포구 양화로 160", 37.5571, 126.9245);

    @Test
    @DisplayName("교환 확인 질문이 열린 뒤 제안자가 제한되면 임박 취소 없이 약속을 취소한다")
    void cancelByMemberRestriction_afterConfirmationOpen_cancelsWithoutImminentPenalty() {
        Appointment canceled = confirmedAppointment().cancelByMemberRestriction(PROPOSER_ID, RESTRICTED_AT);

        assertEquals(AppointmentStatus.CANCELED, canceled.getStatus());
        assertEquals(PROPOSER_ID, canceled.getCanceledByUserId());
        assertEquals(Boolean.FALSE, canceled.getCancelImminent());
        assertEquals(RESTRICTED_AT, canceled.getResolvedAt());
    }

    @Test
    @DisplayName("받는 사람이 제한되어도 확정 약속을 취소자로 기록한다")
    void cancelByMemberRestriction_receiver_cancels() {
        Appointment canceled = confirmedAppointment().cancelByMemberRestriction(RECEIVER_ID, RESTRICTED_AT);

        assertEquals(RECEIVER_ID, canceled.getCanceledByUserId());
        assertEquals(Boolean.FALSE, canceled.getCancelImminent());
    }

    @Test
    @DisplayName("약속 참여자가 아닌 회원 제한은 EXCHANGE_002로 거절한다")
    void cancelByMemberRestriction_nonParticipant_throwsNotParticipant() {
        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> confirmedAppointment().cancelByMemberRestriction(OTHER_MEMBER_ID, RESTRICTED_AT));

        assertEquals(ExchangeErrorCode.NOT_EXCHANGE_PARTICIPANT, exception.getErrorCode());
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, mode = EnumSource.Mode.EXCLUDE, names = {"CONFIRMED"})
    @DisplayName("확정이 아닌 약속은 이용 제한으로 취소하지 않는다")
    void cancelByMemberRestriction_nonConfirmedStatus_throwsInvalidStatus(AppointmentStatus status) {
        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> appointment(status).cancelByMemberRestriction(PROPOSER_ID, RESTRICTED_AT));

        assertEquals(ExchangeErrorCode.INVALID_APPOINTMENT_STATUS, exception.getErrorCode());
    }

    private static Appointment confirmedAppointment() {
        return appointment(AppointmentStatus.CONFIRMED);
    }

    private static Appointment appointment(AppointmentStatus status) {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(31L)), null, 30, 30,
                status == AppointmentStatus.CONFIRMED ? CONFIRMED_AT : null,
                null, List.of(), CREATED_AT, CREATED_AT, null, null);
    }
}
