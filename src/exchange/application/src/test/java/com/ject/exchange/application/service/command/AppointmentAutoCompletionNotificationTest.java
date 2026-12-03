package com.ject.exchange.application.service.command;

import com.ject.common.event.exchange.AppointmentConfirmed;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationType;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.event.AppointmentNotificationEventListener;
import com.ject.exchange.application.event.AppointmentProposalExpired;
import com.ject.exchange.application.event.AppointmentScheduleKeys;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppointmentAutoCompletionNotificationTest {

    private static final Long APPOINTMENT_ID = 10L;
    private static final Long EXCHANGE_ID = 20L;
    private static final Long POST_ID = 30L;
    private static final Long PROPOSER_ID = 40L;
    private static final Long RECEIVER_ID = 50L;
    private static final Long CHAT_ROOM_ID = 60L;
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-01T06:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-11-30T06:00:00Z");
    private static final Instant OPENS_AT = SCHEDULED_AT.plus(Duration.ofMinutes(30));
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    private final List<Object> publishedEvents = new ArrayList<>();
    private FakeExchangeRepository exchangeRepository;
    private FakeAppointmentRepository appointmentRepository;
    private AppointmentNotificationEventListener listener;

    @BeforeEach
    void setUp() {
        exchangeRepository = new FakeExchangeRepository();
        appointmentRepository = new FakeAppointmentRepository(exchangeRepository, CONFIRMED_AT);
        FakePostPort postPort = new FakePostPort();
        FakeChatRoomPort chatRoomPort = new FakeChatRoomPort();
        exchangeRepository.preload(Exchange.of(EXCHANGE_ID, POST_ID, PROPOSER_ID, RECEIVER_ID, OfferType.NEW,
                List.of(), ExchangeStatus.ACTIVE, null, CONFIRMED_AT, CONFIRMED_AT));
        appointmentRepository.preload(appointment(AppointmentStatus.CONFIRMED, null));
        postPort.register(new PostInfo(POST_ID, "치이카와 인형", "thumbnail", RECEIVER_ID,
                PostInfo.Status.RESERVED));
        chatRoomPort.notificationSetting(EXCHANGE_ID, new ChatRoomNotificationSetting(CHAT_ROOM_ID, List.of(
                new ChatRoomNotificationSetting.ParticipantNotificationSetting(PROPOSER_ID, true),
                new ChatRoomNotificationSetting.ParticipantNotificationSetting(RECEIVER_ID, false))));
        listener = new AppointmentNotificationEventListener(appointmentRepository, exchangeRepository, postPort,
                chatRoomPort, publishedEvents::add,
                new com.ject.common.core.time.ServiceTime(java.time.Clock.fixed(CONFIRMED_AT,
                        java.time.ZoneId.of("Asia/Seoul"))));
    }

    @Test
    @DisplayName("약속 확정 커밋 뒤 질문 +24시간 리마인드와 +48시간 자동 완료 예고를 양쪽에 예약한다")
    void onConfirmed_schedulesReminderAndAutoCompleteSoonForBoth() {
        listener.onConfirmed(new AppointmentConfirmed(APPOINTMENT_ID, EXCHANGE_ID, List.of(), List.of(POST_ID),
                CONFIRMED_AT));

        List<NotificationRequested> requests = notifications();
        assertScheduledForBoth(requests, NotificationType.EXCHANGE_CONFIRMATION_REMINDER,
                OPENS_AT.plus(Duration.ofDays(1)), AppointmentScheduleKeys.confirmationReminderKey(APPOINTMENT_ID));
        assertScheduledForBoth(requests, NotificationType.AUTO_COMPLETE_SOON,
                OPENS_AT.plus(Duration.ofDays(2)), AppointmentScheduleKeys.autoCompleteSoonKey(APPOINTMENT_ID));
    }

    @Test
    @DisplayName("자동 완료 이벤트 커밋 뒤 남은 예약을 취소하고 양쪽에 AUTO_COMPLETED를 한 번씩 요청한다")
    void onExchangeCompleted_autoCompleted_cancelsSchedulesAndNotifiesBoth() {
        appointmentRepository.preload(appointment(AppointmentStatus.COMPLETED,
                OPENS_AT.plus(Duration.ofDays(3))));

        listener.onExchangeCompleted(new ExchangeCompleted(APPOINTMENT_ID,
                List.of(PROPOSER_ID, RECEIVER_ID), true));

        List<NotificationRequested> requests = notifications();
        assertTrue(requests.stream().anyMatch(request -> request.receiverIds().isEmpty()
                && AppointmentScheduleKeys.confirmationReminderKey(APPOINTMENT_ID).equals(request.scheduleKey())));
        assertTrue(requests.stream().anyMatch(request -> request.receiverIds().isEmpty()
                && AppointmentScheduleKeys.autoCompleteSoonKey(APPOINTMENT_ID).equals(request.scheduleKey())));
        List<NotificationRequested> completed = requests.stream()
                .filter(request -> request.type() == NotificationType.AUTO_COMPLETED)
                .toList();
        assertEquals(2, completed.size());
        assertEquals(List.of(PROPOSER_ID, RECEIVER_ID), completed.stream()
                .flatMap(request -> request.receiverIds().stream()).sorted().toList());
        NotificationRequested proposer = completed.stream()
                .filter(request -> request.receiverIds().contains(PROPOSER_ID)).findFirst().orElseThrow();
        NotificationRequested receiver = completed.stream()
                .filter(request -> request.receiverIds().contains(RECEIVER_ID)).findFirst().orElseThrow();
        assertEquals(RECEIVER_ID, proposer.senderId());
        assertEquals(PROPOSER_ID, receiver.senderId());
        assertEquals(List.of(PROPOSER_ID), proposer.pushReceiverIds());
        assertTrue(receiver.pushReceiverIds().isEmpty());
    }

    @Test
    @DisplayName("수동 완료 이벤트는 AUTO_COMPLETED 알림을 만들지 않는다")
    void onExchangeCompleted_manual_doesNotNotifyAutoCompleted() {
        listener.onExchangeCompleted(new ExchangeCompleted(APPOINTMENT_ID,
                List.of(PROPOSER_ID, RECEIVER_ID), false));

        assertTrue(notifications().stream().noneMatch(request -> request.type() == NotificationType.AUTO_COMPLETED));
    }

    @Test
    @DisplayName("제안 만료 커밋 뒤 양쪽에 APPOINTMENT_PROPOSAL_EXPIRED를 한 번씩 요청한다")
    void onProposalExpired_notifiesBoth() {
        appointmentRepository.preload(appointment(AppointmentStatus.EXPIRED, CONFIRMED_AT));

        listener.onProposalExpired(new AppointmentProposalExpired(APPOINTMENT_ID, EXCHANGE_ID, CONFIRMED_AT));

        List<NotificationRequested> expired = notifications().stream()
                .filter(request -> request.type() == NotificationType.APPOINTMENT_PROPOSAL_EXPIRED)
                .toList();
        assertEquals(2, expired.size());
        assertEquals(List.of(PROPOSER_ID, RECEIVER_ID), expired.stream()
                .flatMap(request -> request.receiverIds().stream()).sorted().toList());
        assertTrue(expired.stream().allMatch(request ->
                ("appointment:" + APPOINTMENT_ID + ":proposal_expired").equals(request.notificationKey())));
        NotificationRequested proposer = expired.stream()
                .filter(request -> request.receiverIds().contains(PROPOSER_ID)).findFirst().orElseThrow();
        NotificationRequested receiver = expired.stream()
                .filter(request -> request.receiverIds().contains(RECEIVER_ID)).findFirst().orElseThrow();
        assertEquals(RECEIVER_ID, proposer.senderId());
        assertEquals(PROPOSER_ID, receiver.senderId());
        assertEquals(List.of(PROPOSER_ID), proposer.pushReceiverIds());
        assertTrue(receiver.pushReceiverIds().isEmpty());
    }

    private void assertScheduledForBoth(List<NotificationRequested> requests, NotificationType type,
                                        Instant scheduledAt, String scheduleKey) {
        List<NotificationRequested> matching = requests.stream()
                .filter(request -> request.type() == type)
                .toList();
        assertEquals(2, matching.size());
        assertTrue(matching.stream().allMatch(request -> scheduledAt.equals(request.scheduledAt())));
        assertTrue(matching.stream().allMatch(request -> scheduleKey.equals(request.scheduleKey())));
        assertEquals(List.of(PROPOSER_ID, RECEIVER_ID), matching.stream()
                .flatMap(request -> request.receiverIds().stream()).sorted().toList());
    }

    private List<NotificationRequested> notifications() {
        return publishedEvents.stream()
                .filter(NotificationRequested.class::isInstance)
                .map(NotificationRequested.class::cast)
                .toList();
    }

    private static Appointment appointment(AppointmentStatus status, Instant resolvedAt) {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(70L)), null, 30, 30, CONFIRMED_AT, resolvedAt, List.of(),
                CONFIRMED_AT, CONFIRMED_AT);
    }
}
