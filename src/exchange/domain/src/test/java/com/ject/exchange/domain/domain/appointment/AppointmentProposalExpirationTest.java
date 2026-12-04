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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppointmentProposalExpirationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T00:00:00Z");
    private static final Long APPOINTMENT_ID = 10L;
    private static final Long EXCHANGE_ID = 20L;
    private static final Long PROPOSER_ID = 30L;
    private static final Long RECEIVER_ID = 40L;
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    @Test
    @DisplayName("지금 바로 제안은 생성 시각 24시간 뒤에 만료된다")
    void propose_now_expiresAfterTwentyFourHours() {
        Appointment appointment = Appointment.propose(EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID,
                new AppointmentTime(AppointmentTimeType.NOW, null), PLACE, itemIds(), NOW);

        assertEquals(NOW.plus(Duration.ofHours(24)), appointment.getExpiresAt());
    }

    @Test
    @DisplayName("시간 지정 제안은 24시간보다 약속 시각이 빠르면 약속 시각에 만료된다")
    void propose_scheduledBeforeLifetime_expiresAtScheduledTime() {
        Instant scheduledAt = NOW.plus(Duration.ofHours(3));

        Appointment appointment = Appointment.propose(EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, scheduledAt), PLACE, itemIds(), NOW);

        assertEquals(scheduledAt, appointment.getExpiresAt());
    }

    @Test
    @DisplayName("시간 지정 제안은 약속 시각이 24시간보다 늦으면 생성 시각 24시간 뒤에 만료된다")
    void propose_scheduledAfterLifetime_expiresAfterTwentyFourHours() {
        Appointment appointment = Appointment.propose(EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, NOW.plus(Duration.ofDays(3))),
                PLACE, itemIds(), NOW);

        assertEquals(NOW.plus(Duration.ofHours(24)), appointment.getExpiresAt());
    }

    @Test
    @DisplayName("만료 시각 직전은 유효하고 정확히 만료 시각부터 만료 대상이다")
    void expirationBoundary_isInclusive() {
        Appointment appointment = stored(AppointmentStatus.PROPOSED, NOW);

        assertFalse(appointment.isExpirableAt(NOW.minusNanos(1)));
        assertTrue(appointment.isExpirableAt(NOW));
        assertTrue(appointment.isExpirableAt(NOW.plusNanos(1)));
        assertTrue(appointment.isPendingProposalAt(NOW.minusNanos(1)));
        assertFalse(appointment.isPendingProposalAt(NOW));
    }

    @Test
    @DisplayName("만료 대상 제안은 EXPIRED와 처리 시각을 가진 새 객체가 된다")
    void expire_dueProposal_changesStatusAndResolvedAt() {
        Appointment proposal = stored(AppointmentStatus.PROPOSED, NOW);

        Appointment expired = proposal.expire(NOW);

        assertEquals(AppointmentStatus.EXPIRED, expired.getStatus());
        assertEquals(NOW, expired.getResolvedAt());
        assertEquals(AppointmentStatus.PROPOSED, proposal.getStatus());
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PROPOSED"}, mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("PROPOSED가 아닌 상태는 시간이 지나도 만료 대상이 아니다")
    void isExpirableAt_terminalStatus_isFalse(AppointmentStatus status) {
        assertFalse(stored(status, NOW.minusSeconds(1)).isExpirableAt(NOW));
    }

    @Test
    @DisplayName("저장 상태가 PROPOSED여도 만료 시각이면 수락은 EXCHANGE_110이다")
    void accept_dueProposal_throwsExpiredAppointment() {
        Appointment proposal = stored(AppointmentStatus.PROPOSED, NOW);

        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> proposal.accept(RECEIVER_ID, NOW));

        assertEquals(ExchangeErrorCode.EXPIRED_APPOINTMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("EXPIRED 상태의 제안을 수락해도 EXCHANGE_110이다")
    void accept_expiredStatus_throwsExpiredAppointment() {
        Appointment expired = stored(AppointmentStatus.EXPIRED, NOW.minusSeconds(1));

        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> expired.accept(RECEIVER_ID, NOW));

        assertEquals(ExchangeErrorCode.EXPIRED_APPOINTMENT, exception.getErrorCode());
    }

    private static Appointment stored(AppointmentStatus status, Instant expiresAt) {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, NOW.plus(Duration.ofDays(2))), PLACE,
                itemIds(), expiresAt, 30, null, null, null, List.of(),
                NOW.minus(Duration.ofHours(1)), NOW.minus(Duration.ofHours(1)));
    }

    private static AppointmentItemIds itemIds() {
        return new AppointmentItemIds(List.of(50L));
    }
}
