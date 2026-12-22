package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.ExchangeConfirmationOpened;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenExchangeConfirmationServiceTest {

    private static final Long APPOINTMENT_ID = 10L;
    private static final Long EXCHANGE_ID = 20L;
    private static final Instant NOW = Instant.parse("2026-12-22T06:30:00Z");
    private static final Instant SCHEDULED_AT = NOW.minusSeconds(1_800L);
    private static final Instant CONFIRMED_AT = NOW.minusSeconds(1_800L);
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    @Test
    @DisplayName("일반 약속은 약속 시각 30분 뒤에만 교환 확인 개시 이벤트를 한 번 발행한다")
    void openIfDue_scheduledAppointmentAtOpening_publishesEvent() {
        Fixture fixture = fixture(AppointmentTimeType.SCHEDULED, AppointmentStatus.CONFIRMED);

        assertTrue(fixture.service.openIfDue(APPOINTMENT_ID));
        assertEquals(List.of(new ExchangeConfirmationOpened(APPOINTMENT_ID, EXCHANGE_ID, NOW)),
                fixture.publishedEvents);
    }

    @Test
    @DisplayName("지금 바로 약속은 확정 시각 30분 뒤에 교환 확인 개시 이벤트를 발행한다")
    void openIfDue_nowAppointmentAtOpening_publishesEvent() {
        Fixture fixture = fixture(AppointmentTimeType.NOW, AppointmentStatus.CONFIRMED);

        assertTrue(fixture.service.openIfDue(APPOINTMENT_ID));
        assertEquals(List.of(new ExchangeConfirmationOpened(APPOINTMENT_ID, EXCHANGE_ID, NOW)),
                fixture.publishedEvents);
    }

    @Test
    @DisplayName("취소 또는 완료 약속은 개시 시각이 지나도 이벤트를 발행하지 않는다")
    void openIfDue_terminalAppointment_doesNotPublishEvent() {
        for (AppointmentStatus status : List.of(AppointmentStatus.CANCELED, AppointmentStatus.COMPLETED)) {
            Fixture fixture = fixture(AppointmentTimeType.SCHEDULED, status);

            assertFalse(fixture.service.openIfDue(APPOINTMENT_ID));
            assertEquals(List.of(), fixture.publishedEvents);
        }
    }

    private Fixture fixture(AppointmentTimeType timeType, AppointmentStatus status) {
        FakeExchangeRepository exchangeRepository = new FakeExchangeRepository();
        FakeAppointmentRepository appointmentRepository = new FakeAppointmentRepository(exchangeRepository, NOW);
        appointmentRepository.preload(appointment(timeType, status));
        List<Object> publishedEvents = new ArrayList<>();
        ApplicationEventPublisher eventPublisher = publishedEvents::add;
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        return new Fixture(new OpenExchangeConfirmationService(appointmentRepository, serviceTime, eventPublisher),
                publishedEvents);
    }

    private Appointment appointment(AppointmentTimeType timeType, AppointmentStatus status) {
        Instant scheduledAt = timeType == AppointmentTimeType.SCHEDULED ? SCHEDULED_AT : null;
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, 30L, 40L, status,
                new AppointmentTime(timeType, scheduledAt), PLACE, new AppointmentItemIds(List.of(50L)), NOW,
                null, null, CONFIRMED_AT, null, List.of(), NOW, NOW);
    }

    private record Fixture(OpenExchangeConfirmationService service, List<Object> publishedEvents) {
    }
}
