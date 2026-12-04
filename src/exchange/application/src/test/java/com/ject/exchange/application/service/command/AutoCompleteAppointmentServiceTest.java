package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.ConfirmationReply;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.exchange.OfferedItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoCompleteAppointmentServiceTest {

    private static final Long APPOINTMENT_ID = 10L;
    private static final Long EXCHANGE_ID = 20L;
    private static final Long POST_ID = 30L;
    private static final Long ATTACHED_POST_ID = 31L;
    private static final Long ITEM_ID = 32L;
    private static final Long PROPOSER_ID = 40L;
    private static final Long RECEIVER_ID = 50L;
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-01T06:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-11-30T06:00:00Z");
    private static final Instant AUTO_COMPLETION_AT = SCHEDULED_AT.plus(Duration.ofMinutes(30)).plus(Duration.ofDays(3));
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    private final List<Object> publishedEvents = new ArrayList<>();
    private FakeExchangeRepository exchangeRepository;
    private FakeAppointmentRepository appointmentRepository;
    private FakePostLockRepository postLockRepository;
    private FakePostPort postPort;

    @BeforeEach
    void setUp() {
        exchangeRepository = new FakeExchangeRepository();
        appointmentRepository = new FakeAppointmentRepository(exchangeRepository, CONFIRMED_AT);
        postLockRepository = new FakePostLockRepository(appointmentRepository);
        postPort = new FakePostPort();
        exchangeRepository.preload(activeExchange());
        appointmentRepository.preload(confirmed(List.of()));
        postPort.register(post(POST_ID, RECEIVER_ID));
        postPort.register(post(ATTACHED_POST_ID, PROPOSER_ID));
    }

    @Test
    @DisplayName("기한이 지난 무응답 약속은 글 잠금 뒤 약속을 잠그고 한 번 자동 완료한다")
    void autoCompleteIfDue_dueUnanswered_completesOnceAfterLocks() {
        AutoCompleteAppointmentService service = serviceAt(AUTO_COMPLETION_AT);

        assertTrue(service.autoCompleteIfDue(APPOINTMENT_ID));

        assertEquals(List.of(List.of(POST_ID, ATTACHED_POST_ID)), postLockRepository.lockedPostIds());
        assertEquals(List.of(0), postLockRepository.lockedLookupCountsAtLock());
        assertEquals(1, appointmentRepository.lockedLookupCount());
        assertEquals(AppointmentStatus.COMPLETED,
                appointmentRepository.findById(APPOINTMENT_ID).orElseThrow().getStatus());
        assertEquals(ExchangeStatus.COMPLETED,
                exchangeRepository.findById(EXCHANGE_ID).orElseThrow().getStatus());
        assertEquals(List.of(List.of(POST_ID, ATTACHED_POST_ID)), postPort.completeRequests());
        assertEquals(List.of(
                new ExchangeCompleted(APPOINTMENT_ID, List.of(PROPOSER_ID, RECEIVER_ID), true),
                new ExchangeTimelineCompleted(APPOINTMENT_ID, EXCHANGE_ID,
                        List.of(POST_ID, ATTACHED_POST_ID), true, AUTO_COMPLETION_AT)
        ), publishedEvents);

        assertFalse(service.autoCompleteIfDue(APPOINTMENT_ID));
        assertEquals(2, publishedEvents.size());
        assertEquals(1, postPort.completeRequests().size());
    }

    @Test
    @DisplayName("자동 완료 직전 사용자 응답이 저장됐으면 잠금 뒤 완료하지 않는다")
    void autoCompleteIfDue_replyWonRace_doesNothing() {
        appointmentRepository.preload(confirmed(List.of(new ConfirmationReply(PROPOSER_ID,
                com.ject.exchange.domain.domain.appointment.ConfirmationAnswer.DONE, null, null,
                AUTO_COMPLETION_AT.minusNanos(1)))));

        boolean completed = serviceAt(AUTO_COMPLETION_AT).autoCompleteIfDue(APPOINTMENT_ID);

        assertFalse(completed);
        assertEquals(AppointmentStatus.CONFIRMED,
                appointmentRepository.findById(APPOINTMENT_ID).orElseThrow().getStatus());
        assertTrue(postPort.completeRequests().isEmpty());
        assertTrue(publishedEvents.isEmpty());
    }

    @Test
    @DisplayName("자동 완료 기한 전이면 상태와 이벤트를 바꾸지 않는다")
    void autoCompleteIfDue_beforeDeadline_doesNothing() {
        boolean completed = serviceAt(AUTO_COMPLETION_AT.minusNanos(1)).autoCompleteIfDue(APPOINTMENT_ID);

        assertFalse(completed);
        assertEquals(AppointmentStatus.CONFIRMED,
                appointmentRepository.findById(APPOINTMENT_ID).orElseThrow().getStatus());
        assertTrue(postPort.completeRequests().isEmpty());
        assertTrue(publishedEvents.isEmpty());
    }

    private AutoCompleteAppointmentService serviceAt(Instant now) {
        return new AutoCompleteAppointmentService(appointmentRepository, exchangeRepository, postLockRepository,
                postPort, new ServiceTime(Clock.fixed(now, ZoneId.of("Asia/Seoul"))), publishedEvents::add);
    }

    private static Appointment confirmed(List<ConfirmationReply> replies) {
        return Appointment.of(APPOINTMENT_ID, EXCHANGE_ID, PROPOSER_ID, RECEIVER_ID, AppointmentStatus.CONFIRMED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(ITEM_ID)), null, 30, 30, CONFIRMED_AT, null, replies,
                CONFIRMED_AT, CONFIRMED_AT);
    }

    private static Exchange activeExchange() {
        return Exchange.of(EXCHANGE_ID, POST_ID, PROPOSER_ID, RECEIVER_ID, OfferType.POST,
                List.of(OfferedItem.of(ITEM_ID, ATTACHED_POST_ID, null, null, null, 0)),
                ExchangeStatus.ACTIVE, null, CONFIRMED_AT, CONFIRMED_AT);
    }

    private static PostInfo post(Long id, Long ownerId) {
        return new PostInfo(id, "글 " + id, "thumbnail", ownerId, PostInfo.Status.RESERVED);
    }
}
