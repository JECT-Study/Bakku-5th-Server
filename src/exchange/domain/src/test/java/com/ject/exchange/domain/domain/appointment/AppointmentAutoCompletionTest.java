package com.ject.exchange.domain.domain.appointment;

import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.ConfirmationReply;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppointmentAutoCompletionTest {

    private static final Instant SCHEDULED_AT = Instant.parse("2026-11-23T06:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-11-22T08:00:00Z");
    private static final Instant SCHEDULED_OPENS_AT = SCHEDULED_AT.plus(Duration.ofMinutes(30));
    private static final Instant NOW_OPENS_AT = CONFIRMED_AT.plus(Duration.ofMinutes(30));
    private static final Duration AUTO_COMPLETION_DELAY = Duration.ofDays(3);
    private static final Long PROPOSER_ID = 100L;
    private static final Long RECEIVER_ID = 200L;
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    @Test
    @DisplayName("시간 지정 약속의 자동 완료 기한은 교환 확인 질문 시각부터 3일 뒤다")
    void autoCompletionAt_scheduled_isThreeDaysAfterConfirmationOpens() {
        assertEquals(SCHEDULED_OPENS_AT.plus(AUTO_COMPLETION_DELAY), confirmedScheduled().autoCompletionAt());
    }

    @Test
    @DisplayName("지금 바로 약속의 자동 완료 기한은 확정 시각 30분 뒤부터 3일 뒤다")
    void autoCompletionAt_now_isThreeDaysAfterConfirmedAtAndDelay() {
        assertEquals(NOW_OPENS_AT.plus(AUTO_COMPLETION_DELAY), confirmedNow().autoCompletionAt());
    }

    @Test
    @DisplayName("자동 완료 기한 1나노초 전에는 완료할 수 없고 정각부터 가능하다")
    void isAutoCompletableAt_boundary() {
        Appointment appointment = confirmedScheduled();
        Instant deadline = appointment.autoCompletionAt();

        assertFalse(appointment.isAutoCompletableAt(deadline.minusNanos(1)));
        assertTrue(appointment.isAutoCompletableAt(deadline));
        assertTrue(appointment.isAutoCompletableAt(deadline.plusSeconds(1)));
    }

    @Test
    @DisplayName("기한이 지난 무응답 확정 약속을 자동 완료하면 COMPLETED와 실제 처리 시각을 기록한다")
    void autoComplete_dueUnanswered_completesAtProcessingTime() {
        Appointment appointment = confirmedScheduled();
        Instant processedAt = appointment.autoCompletionAt().plusSeconds(10);

        Appointment completed = appointment.autoComplete(processedAt);

        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());
        assertEquals(processedAt, completed.getResolvedAt());
        assertTrue(completed.getConfirmationReplies().isEmpty());
        assertEquals(AppointmentStatus.CONFIRMED, appointment.getStatus());
    }

    @Test
    @DisplayName("기한 전 자동 완료는 거부한다")
    void autoComplete_beforeDeadline_throws() {
        Appointment appointment = confirmedScheduled();

        assertThrows(ExchangeException.class,
                () -> appointment.autoComplete(appointment.autoCompletionAt().minusNanos(1)));
    }

    @Test
    @DisplayName("한 명이라도 응답한 확정 약속은 자동 완료 대상이 아니다")
    void autoComplete_withReply_throws() {
        Appointment answeredButConfirmed = appointment(AppointmentStatus.CONFIRMED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT),
                List.of(new ConfirmationReply(PROPOSER_ID, ConfirmationAnswer.DONE, null, null,
                        SCHEDULED_OPENS_AT)));

        assertFalse(answeredButConfirmed.isAutoCompletableAt(
                SCHEDULED_OPENS_AT.plus(AUTO_COMPLETION_DELAY)));
        assertThrows(ExchangeException.class, () -> answeredButConfirmed.autoComplete(
                SCHEDULED_OPENS_AT.plus(AUTO_COMPLETION_DELAY)));
    }

    @Test
    @DisplayName("이미 완료되거나 취소된 약속은 자동 완료할 수 없다")
    void autoComplete_terminalStatus_throws() {
        Instant due = SCHEDULED_OPENS_AT.plus(AUTO_COMPLETION_DELAY);
        Appointment completed = appointment(AppointmentStatus.COMPLETED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), List.of());
        Appointment canceled = appointment(AppointmentStatus.CANCELED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), List.of());

        assertFalse(completed.isAutoCompletableAt(due));
        assertFalse(canceled.isAutoCompletableAt(due));
        assertThrows(ExchangeException.class, () -> completed.autoComplete(due));
        assertThrows(ExchangeException.class, () -> canceled.autoComplete(due));
    }

    private static Appointment confirmedScheduled() {
        return appointment(AppointmentStatus.CONFIRMED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), List.of());
    }

    private static Appointment confirmedNow() {
        return appointment(AppointmentStatus.CONFIRMED,
                new AppointmentTime(AppointmentTimeType.NOW, null), List.of());
    }

    private static Appointment appointment(AppointmentStatus status, AppointmentTime time,
                                           List<ConfirmationReply> replies) {
        return Appointment.of(3L, 1L, PROPOSER_ID, RECEIVER_ID, status, time, PLACE,
                new AppointmentItemIds(List.of(31L)), null, 30, 30, CONFIRMED_AT,
                null, replies, CONFIRMED_AT, CONFIRMED_AT);
    }
}
