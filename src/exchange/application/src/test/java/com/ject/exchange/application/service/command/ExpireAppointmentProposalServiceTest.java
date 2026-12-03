package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.event.AppointmentProposalExpired;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpireAppointmentProposalServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T00:00:00Z");
    private static final Long APPOINTMENT_ID = 10L;
    private static final Long EXCHANGE_ID = 20L;
    private static final Long POST_ID = 30L;
    private static final Long PROPOSER_ID = 40L;
    private static final Long RECEIVER_ID = 50L;
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    private final List<Object> publishedEvents = new ArrayList<>();
    private FakeAppointmentRepository appointmentRepository;
    private FakePostLockRepository postLockRepository;
    private ExpireAppointmentProposalService service;

    @BeforeEach
    void setUp() {
        FakeExchangeRepository exchangeRepository = new FakeExchangeRepository();
        exchangeRepository.preload(Exchange.of(EXCHANGE_ID, POST_ID, PROPOSER_ID, RECEIVER_ID, OfferType.NEW,
                List.of(), ExchangeStatus.ACTIVE, null, NOW.minusSeconds(1), NOW.minusSeconds(1)));
        appointmentRepository = new FakeAppointmentRepository(exchangeRepository, NOW.minusSeconds(1));
        postLockRepository = new FakePostLockRepository(appointmentRepository);
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        service = new ExpireAppointmentProposalService(appointmentRepository, postLockRepository,
                serviceTime, publishedEvents::add);
    }

    @Test
    @DisplayName("기한이 된 제안은 글 잠금 뒤 행 잠금으로 EXPIRED 저장하고 이벤트를 한 번 발행한다")
    void expireIfDue_dueProposal_expiresAfterLocksAndPublishesEvent() {
        appointmentRepository.preload(appointment(AppointmentStatus.PROPOSED, NOW));

        boolean expired = service.expireIfDue(APPOINTMENT_ID);

        assertTrue(expired);
        assertEquals(List.of(List.of(POST_ID)), postLockRepository.lockedPostIds());
        assertEquals(List.of(0), postLockRepository.lockedLookupCountsAtLock());
        assertEquals(1, appointmentRepository.lockedLookupCount());
        assertEquals(AppointmentStatus.EXPIRED, stored().getStatus());
        assertEquals(NOW, stored().getResolvedAt());
        assertEquals(List.of(new AppointmentProposalExpired(APPOINTMENT_ID, EXCHANGE_ID, NOW)), publishedEvents);
    }

    @Test
    @DisplayName("같은 후보를 반복 처리하면 두 번째는 no-op이고 이벤트도 중복되지 않는다")
    void expireIfDue_repeated_isIdempotent() {
        appointmentRepository.preload(appointment(AppointmentStatus.PROPOSED, NOW));

        assertTrue(service.expireIfDue(APPOINTMENT_ID));
        assertFalse(service.expireIfDue(APPOINTMENT_ID));

        assertEquals(1, appointmentRepository.saveCount());
        assertEquals(1, publishedEvents.size());
    }

    @Test
    @DisplayName("만료 시각 전 후보는 잠금 뒤 재검증에서 no-op이다")
    void expireIfDue_beforeExpiry_doesNothing() {
        appointmentRepository.preload(appointment(AppointmentStatus.PROPOSED, NOW.plusSeconds(1)));

        assertFalse(service.expireIfDue(APPOINTMENT_ID));

        assertEquals(0, appointmentRepository.saveCount());
        assertTrue(publishedEvents.isEmpty());
        assertEquals(AppointmentStatus.PROPOSED, stored().getStatus());
    }

    private Appointment stored() {
        return appointmentRepository.findById(APPOINTMENT_ID).orElseThrow();
    }

    private static Appointment appointment(AppointmentStatus status, Instant expiresAt) {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, NOW.plusSeconds(60)), PLACE,
                new AppointmentItemIds(List.of(70L)), expiresAt, 30, null, null, null, List.of(),
                NOW.minusSeconds(1), NOW.minusSeconds(1));
    }
}
