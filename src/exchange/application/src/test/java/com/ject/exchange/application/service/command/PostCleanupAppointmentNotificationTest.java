package com.ject.exchange.application.service.command;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationType;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.event.AppointmentNotificationEventListener;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
class PostCleanupAppointmentNotificationTest {

    private static final Long APPOINTMENT_ID = 3L;
    private static final Long EXCHANGE_ID = 11L;
    private static final Long POST_ID = 21L;
    private static final Long PROPOSER_ID = 100L;
    private static final Long RECEIVER_ID = 200L;
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant CREATED_AT = Instant.parse("2026-11-30T03:00:00Z");

    @Test
    @DisplayName("게시글 정리 취소는 예약 2종을 취소하지만 상대 약속 취소 알림은 만들지 않는다")
    void onCanceled_postCleanup_cancelsSchedulesWithoutCanceledNotification() {
        FakeExchangeRepository exchangeRepository = new FakeExchangeRepository();
        exchangeRepository.preload(Exchange.of(EXCHANGE_ID, POST_ID, PROPOSER_ID, RECEIVER_ID,
                OfferType.NEW, List.of(), ExchangeStatus.ACTIVE, null, CREATED_AT, CREATED_AT));
        FakeAppointmentRepository appointmentRepository =
                new FakeAppointmentRepository(exchangeRepository, CREATED_AT);
        appointmentRepository.preload(canceledAppointment());
        FakePostPort postPort = new FakePostPort();
        postPort.register(new PostInfo(POST_ID, "치이카와 키링", "post/key.jpg",
                RECEIVER_ID, PostInfo.Status.AVAILABLE));
        FakeChatRoomPort chatRoomPort = new FakeChatRoomPort();
        chatRoomPort.notificationSetting(EXCHANGE_ID,
                new ChatRoomNotificationSetting(7_000L, List.of(
                        new ChatRoomNotificationSetting.ParticipantNotificationSetting(PROPOSER_ID, true),
                        new ChatRoomNotificationSetting.ParticipantNotificationSetting(RECEIVER_ID, true))));
        List<Object> published = new ArrayList<>();
        AppointmentNotificationEventListener listener = new AppointmentNotificationEventListener(
                appointmentRepository, exchangeRepository, postPort, chatRoomPort, published::add,
                new com.ject.common.core.time.ServiceTime(java.time.Clock.fixed(OCCURRED_AT,
                        java.time.ZoneId.of("Asia/Seoul"))));

        listener.onCanceled(new AppointmentCanceled(APPOINTMENT_ID, EXCHANGE_ID, List.of(POST_ID),
                AppointmentCancellationSource.POST_CLEANUP, OCCURRED_AT));

        List<NotificationRequested> requests = published.stream()
                .map(NotificationRequested.class::cast)
                .toList();
        assertEquals(List.of(NotificationType.APPOINTMENT_REMINDER, NotificationType.EXCHANGE_CONFIRMATION,
                        NotificationType.EXCHANGE_CONFIRMATION_REMINDER, NotificationType.AUTO_COMPLETE_SOON),
                requests.stream().map(NotificationRequested::type).toList());
        assertTrue(requests.stream().allMatch(request -> request.receiverIds().isEmpty()));
    }

    private static Appointment canceledAppointment() {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID,
                AppointmentStatus.CANCELED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, Instant.parse("2026-12-03T03:00:00Z")),
                new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245),
                new AppointmentItemIds(List.of(41L)), null, 30, 30,
                Instant.parse("2026-12-01T03:00:00Z"), OCCURRED_AT, List.of(),
                CREATED_AT, CREATED_AT, null, false);
    }
}
