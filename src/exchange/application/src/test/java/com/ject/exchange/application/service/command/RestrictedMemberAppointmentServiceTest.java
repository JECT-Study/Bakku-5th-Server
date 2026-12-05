package com.ject.exchange.application.service.command;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.exchange.OfferedItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestrictedMemberAppointmentServiceTest {

    private static final Long RESTRICTED_MEMBER_ID = 100L;
    private static final Long COUNTERPART_MEMBER_ID = 200L;
    private static final Long THIRD_MEMBER_ID = 300L;
    private static final Long CONFIRMED_APPOINTMENT_ID = 3L;
    private static final Long PROPOSED_APPOINTMENT_ID = 4L;
    private static final Long EXCHANGE_ID = 11L;
    private static final Long POST_ID = 21L;
    private static final Long SOURCE_POST_ID = 31L;
    private static final Instant RESTRICTED_AT = Instant.parse("2026-12-05T03:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-12-04T03:00:00Z");
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-05T01:00:00Z");
    private static final Instant CREATED_AT = Instant.parse("2026-12-03T03:00:00Z");
    private static final Place PLACE = new Place(
            "홍대입구역 3번 출구 앞 편의점", "서울 마포구 양화로 160", 37.5571, 126.9245);

    private FakeExchangeRepository exchangeRepository;
    private FakeAppointmentRepository appointmentRepository;
    private FakePostLockRepository postLockRepository;
    private List<Object> publishedEvents;
    private RestrictedMemberAppointmentService service;

    @BeforeEach
    void setUp() {
        exchangeRepository = new FakeExchangeRepository();
        appointmentRepository = new FakeAppointmentRepository(exchangeRepository, CREATED_AT);
        postLockRepository = new FakePostLockRepository(appointmentRepository);
        publishedEvents = new ArrayList<>();
        service = new RestrictedMemberAppointmentService(appointmentRepository, postLockRepository, publishedEvents::add);
    }

    @Test
    @DisplayName("제한 회원의 확정 약속을 취소하고 기존 취소 이벤트를 발행한다")
    void cancelConfirmedAppointments_confirmedAppointment_cancelsAndPublishesEvent() {
        preload(CONFIRMED_APPOINTMENT_ID, AppointmentStatus.CONFIRMED, RESTRICTED_MEMBER_ID, COUNTERPART_MEMBER_ID);

        service.cancelConfirmedAppointments(RESTRICTED_MEMBER_ID, RESTRICTED_AT);

        Appointment canceled = appointmentRepository.findById(CONFIRMED_APPOINTMENT_ID).orElseThrow();
        assertEquals(AppointmentStatus.CANCELED, canceled.getStatus());
        assertEquals(RESTRICTED_MEMBER_ID, canceled.getCanceledByUserId());
        assertEquals(Boolean.FALSE, canceled.getCancelImminent());
        assertEquals(List.of(new AppointmentCanceled(CONFIRMED_APPOINTMENT_ID, EXCHANGE_ID,
                List.of(POST_ID, SOURCE_POST_ID), AppointmentCancellationSource.DIRECT, RESTRICTED_AT)), publishedEvents);
        assertEquals(List.of(List.of(POST_ID, SOURCE_POST_ID)), postLockRepository.lockedPostIds());
        assertEquals(List.of(0), postLockRepository.lockedLookupCountsAtLock());
    }

    @Test
    @DisplayName("받는 사람이 제한되어도 확정 약속을 취소한다")
    void cancelConfirmedAppointments_restrictedReceiver_cancels() {
        preload(CONFIRMED_APPOINTMENT_ID, AppointmentStatus.CONFIRMED, THIRD_MEMBER_ID, RESTRICTED_MEMBER_ID);

        service.cancelConfirmedAppointments(RESTRICTED_MEMBER_ID, RESTRICTED_AT);

        assertEquals(AppointmentStatus.CANCELED,
                appointmentRepository.findById(CONFIRMED_APPOINTMENT_ID).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("제안·종료 약속만 있으면 저장과 이벤트가 없다")
    void cancelConfirmedAppointments_withoutConfirmedAppointment_doesNothing() {
        preload(PROPOSED_APPOINTMENT_ID, AppointmentStatus.PROPOSED, RESTRICTED_MEMBER_ID, COUNTERPART_MEMBER_ID);

        service.cancelConfirmedAppointments(RESTRICTED_MEMBER_ID, RESTRICTED_AT);

        assertEquals(AppointmentStatus.PROPOSED,
                appointmentRepository.findById(PROPOSED_APPOINTMENT_ID).orElseThrow().getStatus());
        assertEquals(0, appointmentRepository.saveCount());
        assertTrue(publishedEvents.isEmpty());
        assertTrue(postLockRepository.lockedPostIds().isEmpty());
    }

    @Test
    @DisplayName("후보 조회 뒤 이미 취소된 약속은 다시 저장하거나 이벤트를 발행하지 않는다")
    void cancelConfirmedAppointments_statusChangedAfterCandidateQuery_skips() {
        preload(CONFIRMED_APPOINTMENT_ID, AppointmentStatus.CANCELED, RESTRICTED_MEMBER_ID, COUNTERPART_MEMBER_ID);
        FakeAppointmentRepository staleCandidateRepository = new FakeAppointmentRepository(exchangeRepository, CREATED_AT) {
            @Override
            public List<Long> findIdsByMemberIdAndStatuses(Long memberId,
                                                            java.util.Collection<AppointmentStatus> statuses) {
                return List.of(CONFIRMED_APPOINTMENT_ID);
            }
        };
        staleCandidateRepository.preload(appointment(CONFIRMED_APPOINTMENT_ID, AppointmentStatus.CANCELED,
                RESTRICTED_MEMBER_ID, COUNTERPART_MEMBER_ID));
        List<Object> events = new ArrayList<>();
        RestrictedMemberAppointmentService staleCandidateService = new RestrictedMemberAppointmentService(
                staleCandidateRepository, new FakePostLockRepository(staleCandidateRepository), events::add);

        staleCandidateService.cancelConfirmedAppointments(RESTRICTED_MEMBER_ID, RESTRICTED_AT);

        assertEquals(0, staleCandidateRepository.saveCount());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("제한 후 약속 취소는 원본 제한 커밋과 분리된 새 트랜잭션에서 실행한다")
    void cancelConfirmedAppointments_startsRequiresNewTransaction() throws NoSuchMethodException {
        Method method = RestrictedMemberAppointmentService.class.getDeclaredMethod(
                "cancelConfirmedAppointments", Long.class, Instant.class);

        Transactional annotation = method.getAnnotation(Transactional.class);

        assertEquals(Propagation.REQUIRES_NEW, annotation.propagation());
    }

    private void preload(Long appointmentId, AppointmentStatus status, Long proposerId, Long receiverId) {
        exchangeRepository.preload(Exchange.of(EXCHANGE_ID, POST_ID, proposerId, receiverId, OfferType.POST,
                List.of(OfferedItem.of(41L, SOURCE_POST_ID, null, null, null, 0)),
                ExchangeStatus.ACTIVE, null, CREATED_AT, CREATED_AT));
        appointmentRepository.preload(appointment(appointmentId, status, proposerId, receiverId));
    }

    private static Appointment appointment(Long appointmentId, AppointmentStatus status, Long proposerId, Long receiverId) {
        return Appointment.of(appointmentId, EXCHANGE_ID, proposerId, receiverId, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(41L)), null, 30, 30,
                status == AppointmentStatus.CONFIRMED ? CONFIRMED_AT : null,
                null, List.of(), CREATED_AT, CREATED_AT, null, null);
    }
}
