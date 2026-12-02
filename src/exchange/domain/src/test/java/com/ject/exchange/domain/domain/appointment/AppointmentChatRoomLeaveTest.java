package com.ject.exchange.domain.domain.appointment;

import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.ConfirmationReply;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("183-chatroom-exit-exchange")
class AppointmentChatRoomLeaveTest {

    private static final Long REQUESTER_ID = 100L;
    private static final Long OWNER_ID = 200L;
    private static final Instant SCHEDULED_AT = Instant.parse("2026-11-29T06:00:00Z");
    private static final Instant OPENS_AT = SCHEDULED_AT.plus(Duration.ofMinutes(30));
    private static final Instant CONFIRMED_AT = Instant.parse("2026-11-28T06:00:00Z");

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-4")
    @DisplayName("교환 확인이 열린 정각에 무응답 참여자가 나가면 응답 위조 없이 COMPLETED다")
    void completeByChatRoomLeave_atOpenWithoutReplies_completesWithoutReply() {
        Appointment confirmed = appointment(AppointmentStatus.CONFIRMED, List.of());

        Appointment completed = confirmed.completeByChatRoomLeave(REQUESTER_ID, OPENS_AT);

        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());
        assertEquals(OPENS_AT, completed.getResolvedAt());
        assertTrue(completed.getConfirmationReplies().isEmpty());
        assertEquals(AppointmentStatus.CONFIRMED, confirmed.getStatus());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-3")
    @DisplayName("교환 확인이 열리기 전에는 자동 완료할 수 없다")
    void completeByChatRoomLeave_beforeOpen_throwsConfirmationNotOpen() {
        assertError(ExchangeErrorCode.CONFIRMATION_NOT_OPEN,
                () -> appointment(AppointmentStatus.CONFIRMED, List.of())
                        .completeByChatRoomLeave(REQUESTER_ID, OPENS_AT.minusNanos(1)));
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-4")
    @DisplayName("한 명이라도 교환 확인에 응답했으면 나가기로 결과를 덮지 않는다")
    void completeByChatRoomLeave_existingReply_throwsAlreadyAnswered() {
        ConfirmationReply reply = new ConfirmationReply(OWNER_ID, ConfirmationAnswer.NOT_MET,
                NotMetReason.OTHER, "만나지 못했어요", OPENS_AT);

        assertError(ExchangeErrorCode.CONFIRMATION_ALREADY_ANSWERED,
                () -> appointment(AppointmentStatus.CONFIRMED, List.of(reply))
                        .completeByChatRoomLeave(REQUESTER_ID, OPENS_AT.plusSeconds(1)));
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-7")
    @DisplayName("약속 참여자가 아닌 회원은 나가기 자동 완료를 요청할 수 없다")
    void completeByChatRoomLeave_nonParticipant_throwsNotParticipant() {
        assertError(ExchangeErrorCode.NOT_EXCHANGE_PARTICIPANT,
                () -> appointment(AppointmentStatus.CONFIRMED, List.of())
                        .completeByChatRoomLeave(999L, OPENS_AT));
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-7")
    @DisplayName("확정 상태가 아닌 약속은 나가기 자동 완료할 수 없다")
    void completeByChatRoomLeave_notConfirmed_throwsInvalidStatus() {
        assertError(ExchangeErrorCode.INVALID_APPOINTMENT_STATUS,
                () -> appointment(AppointmentStatus.CANCELED, List.of())
                        .completeByChatRoomLeave(REQUESTER_ID, OPENS_AT));
    }

    private static Appointment appointment(AppointmentStatus status, List<ConfirmationReply> replies) {
        return Appointment.of(3L, 1L, REQUESTER_ID, OWNER_ID, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT),
                new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245),
                new AppointmentItemIds(List.of(31L)), null, 30, 30, CONFIRMED_AT,
                null, replies, CONFIRMED_AT.minusSeconds(60), CONFIRMED_AT);
    }

    private static void assertError(ExchangeErrorCode expected, Runnable action) {
        ExchangeException exception = assertThrows(ExchangeException.class, action::run);
        assertEquals(expected, exception.getErrorCode());
    }
}
