package com.ject.exchange.application.service.contract;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.contract.ChatRoomLeaveAction;
import com.ject.exchange.application.contract.ChatRoomLeaveResult;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.ExchangeRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("183-chatroom-exit-exchange")
class ChatRoomLeaveCommandServiceTest {

    private static final Long EXCHANGE_ID = 1L;
    private static final Long APPOINTMENT_ID = 3L;
    private static final Long POST_ID = 10L;
    private static final Long REQUESTER_ID = 101L;
    private static final Long OWNER_ID = 202L;
    private static final Instant SCHEDULED_AT = Instant.parse("2026-11-29T06:00:00Z");
    private static final Instant OPENS_AT = Instant.parse("2026-11-29T06:30:00Z");

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-1")
    @Tag("AC:183-chatroom-exit-exchange:AC-6")
    @DisplayName("확정 약속이 없으면 대상 글을 잠그고 어떤 상태나 이벤트도 바꾸지 않는다")
    void leave_withoutConfirmedAppointment_returnsNone() {
        Fixture fixture = fixture(OPENS_AT.minusSeconds(1));

        ChatRoomLeaveResult result = fixture.service.leave(EXCHANGE_ID, REQUESTER_ID);

        assertEquals(new ChatRoomLeaveResult(ChatRoomLeaveAction.NONE, List.of()), result);
        assertEquals(List.of(List.of(POST_ID)), fixture.postLockRepository.calls);
        assertTrue(fixture.postPort.released.isEmpty());
        assertTrue(fixture.postPort.completed.isEmpty());
        assertTrue(fixture.eventPublisher.events.isEmpty());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-3")
    @DisplayName("질문 전 확정 약속은 나간 회원으로 취소하고 관련 글 예약을 해제한다")
    void leave_beforeConfirmationOpen_cancelsAndReleasesPosts() {
        Instant now = OPENS_AT.minusSeconds(1);
        Fixture fixture = fixture(now);
        fixture.appointmentRepository.save(confirmedAppointment());

        ChatRoomLeaveResult result = fixture.service.leave(EXCHANGE_ID, REQUESTER_ID);

        assertEquals(ChatRoomLeaveAction.APPOINTMENT_CANCELED, result.action());
        Appointment canceled = fixture.appointmentRepository.findById(APPOINTMENT_ID).orElseThrow();
        assertEquals(AppointmentStatus.CANCELED, canceled.getStatus());
        assertEquals(REQUESTER_ID, canceled.getCanceledByUserId());
        assertEquals(now, canceled.getResolvedAt());
        assertEquals(List.of(POST_ID), fixture.postPort.released);
        assertEquals(List.of(new AppointmentCanceled(APPOINTMENT_ID, EXCHANGE_ID, List.of(POST_ID),
                AppointmentCancellationSource.CHAT_ROOM_LEAVE, now)), fixture.eventPublisher.events);
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-4")
    @Tag("AC:183-chatroom-exit-exchange:AC-5")
    @DisplayName("질문 후 무응답 확정 약속은 약속·교환·글을 완료하고 자동 완료 이벤트를 한 번 발행한다")
    void leave_afterConfirmationOpen_completesAllAndPublishesOnce() {
        Fixture fixture = fixture(OPENS_AT);
        fixture.appointmentRepository.save(confirmedAppointment());

        ChatRoomLeaveResult result = fixture.service.leave(EXCHANGE_ID, OWNER_ID);

        assertEquals(new ChatRoomLeaveResult(ChatRoomLeaveAction.EXCHANGE_COMPLETED, List.of(POST_ID)), result);
        assertEquals(AppointmentStatus.COMPLETED,
                fixture.appointmentRepository.findById(APPOINTMENT_ID).orElseThrow().getStatus());
        assertEquals(ExchangeStatus.COMPLETED, fixture.exchangeRepository.exchange.getStatus());
        assertEquals(List.of(POST_ID), fixture.postPort.completed);
        assertEquals(List.of(
                new ExchangeCompleted(APPOINTMENT_ID, List.of(REQUESTER_ID, OWNER_ID), true),
                new ExchangeTimelineCompleted(APPOINTMENT_ID, EXCHANGE_ID, List.of(POST_ID), true, OPENS_AT)),
                fixture.eventPublisher.events);
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-6")
    @DisplayName("교환이 이미 완료됐으면 남아 있는 확정 약속을 다시 취소·완료하지 않는다")
    void leave_completedExchangeWithConfirmedAppointment_preservesResult() {
        Fixture fixture = fixture(OPENS_AT);
        fixture.exchangeRepository.exchange = activeExchange().complete(OPENS_AT.minusSeconds(1));
        fixture.appointmentRepository.save(confirmedAppointment());

        ChatRoomLeaveResult result = fixture.service.leave(EXCHANGE_ID, REQUESTER_ID);

        assertEquals(new ChatRoomLeaveResult(ChatRoomLeaveAction.NONE, List.of()), result);
        assertEquals(AppointmentStatus.CONFIRMED,
                fixture.appointmentRepository.findById(APPOINTMENT_ID).orElseThrow().getStatus());
        assertTrue(fixture.postPort.released.isEmpty());
        assertTrue(fixture.postPort.completed.isEmpty());
        assertTrue(fixture.eventPublisher.events.isEmpty());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-13")
    @DisplayName("잠금 전후 확정 약속 ID가 바뀌면 같은 글 집합이어도 부분 처리하지 않는다")
    void leave_confirmedAppointmentChangedWhileLocking_failsExplicitly() {
        Fixture fixture = fixture(OPENS_AT);
        fixture.appointmentRepository.save(confirmedAppointment());
        fixture.appointmentRepository.save(confirmedAppointment(4L));
        fixture.appointmentRepository.scriptedConfirmedIds = List.of(APPOINTMENT_ID, 4L);

        assertThrows(IllegalStateException.class,
                () -> fixture.service.leave(EXCHANGE_ID, REQUESTER_ID));

        assertEquals(AppointmentStatus.CONFIRMED,
                fixture.appointmentRepository.findById(4L).orElseThrow().getStatus());
        assertTrue(fixture.postPort.released.isEmpty());
        assertTrue(fixture.postPort.completed.isEmpty());
        assertTrue(fixture.eventPublisher.events.isEmpty());
    }

    private static Fixture fixture(Instant now) {
        FakeExchangeRepository exchangeRepository = new FakeExchangeRepository(activeExchange());
        FakeAppointmentRepository appointmentRepository = new FakeAppointmentRepository();
        RecordingPostLockRepository postLockRepository = new RecordingPostLockRepository();
        RecordingPostPort postPort = new RecordingPostPort();
        RecordingEventPublisher eventPublisher = new RecordingEventPublisher();
        ChatRoomLeaveCommandService service = new ChatRoomLeaveCommandService(exchangeRepository,
                appointmentRepository, postLockRepository, postPort,
                new ServiceTime(Clock.fixed(now, ZoneOffset.UTC)), eventPublisher);
        return new Fixture(service, exchangeRepository, appointmentRepository, postLockRepository, postPort,
                eventPublisher);
    }

    private static Exchange activeExchange() {
        return Exchange.of(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID, OfferType.NEW, List.of(),
                ExchangeStatus.ACTIVE, null, OPENS_AT.minusSeconds(3600), OPENS_AT.minusSeconds(3600));
    }

    private static Appointment confirmedAppointment() {
        return confirmedAppointment(APPOINTMENT_ID);
    }

    private static Appointment confirmedAppointment(Long appointmentId) {
        return Appointment.of(appointmentId, EXCHANGE_ID, REQUESTER_ID, OWNER_ID, AppointmentStatus.CONFIRMED,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT),
                new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245),
                new AppointmentItemIds(List.of(31L)), null, 30, 30,
                OPENS_AT.minusSeconds(7200), OPENS_AT.minusSeconds(7200), OPENS_AT.minusSeconds(7200));
    }

    private record Fixture(ChatRoomLeaveCommandService service, FakeExchangeRepository exchangeRepository,
                           FakeAppointmentRepository appointmentRepository,
                           RecordingPostLockRepository postLockRepository, RecordingPostPort postPort,
                           RecordingEventPublisher eventPublisher) { }

    private static final class FakeExchangeRepository implements ExchangeRepository {
        private Exchange exchange;
        private FakeExchangeRepository(Exchange exchange) { this.exchange = exchange; }
        @Override public Exchange save(Exchange exchange) { this.exchange = exchange; return exchange; }
        @Override public Optional<Exchange> findById(Long id) { return exchange.getId().equals(id) ? Optional.of(exchange) : Optional.empty(); }
        @Override public Optional<Exchange> findByIdForUpdate(Long id) { return findById(id); }
        @Override public Optional<Long> findPostIdOf(Long id) { return findById(id).map(Exchange::getPostId); }
        @Override public boolean existsCompletedByPostIdExcludingExchange(Long postId, Long excludedExchangeId) { return false; }
        @Override public List<Long> findIdsByOfferedSourcePostIdIn(Collection<Long> postIds) { return List.of(); }
        @Override public List<Exchange> findActiveByPostIdOrderByCreatedAt(Long postId) { return List.of(); }
    }

    private static final class FakeAppointmentRepository implements AppointmentRepository {
        private final Map<Long, Appointment> appointments = new LinkedHashMap<>();
        private List<Long> scriptedConfirmedIds = List.of();
        private int confirmedLookupCount;
        @Override public Appointment save(Appointment appointment) { appointments.put(appointment.getId(), appointment); return appointment; }
        @Override public Optional<Appointment> findById(Long id) { return Optional.ofNullable(appointments.get(id)); }
        @Override public List<Appointment> findAllByExchangeId(Long exchangeId) { return appointments.values().stream().filter(a -> a.getExchangeId().equals(exchangeId)).toList(); }
        @Override public Optional<Long> findConfirmedIdByExchangeId(Long exchangeId) {
            if (confirmedLookupCount < scriptedConfirmedIds.size()) {
                return Optional.ofNullable(scriptedConfirmedIds.get(confirmedLookupCount++));
            }
            return appointments.values().stream()
                    .filter(appointment -> appointment.getExchangeId().equals(exchangeId))
                    .filter(appointment -> appointment.getStatus() == AppointmentStatus.CONFIRMED)
                    .map(Appointment::getId)
                    .findFirst();
        }
        @Override public boolean existsPendingProposalOnPost(Long postId, Long excludedExchangeId, Instant now) { return false; }
        @Override public Optional<Appointment> findByIdForUpdate(Long id) { return findById(id); }
        @Override public List<Long> findPostIdsOf(Long appointmentId) { return appointments.containsKey(appointmentId) ? List.of(POST_ID) : List.of(); }
        @Override public Set<Long> findPostIdsBoundBy(Collection<Long> postIds, AppointmentStatus status, Long excludedExchangeId) { return Set.of(); }
        @Override public List<Appointment> findPendingProposalsInvolving(Collection<Long> postIds, Long excludedExchangeId, Instant now) { return List.of(); }
        @Override public int countConfirmedByMemberId(Long memberId) { return 0; }
        @Override public List<Long> findIdsByMemberIdAndStatuses(Long memberId, Collection<AppointmentStatus> statuses) { return List.of(); }
        @Override public List<Long> findIdsByPostIdAndStatuses(Long postId, Collection<AppointmentStatus> statuses) { return List.of(); }
        @Override public Map<Long, Long> findExchangeIdsByAppointmentIdIn(Collection<Long> appointmentIds) {
            return appointments.values().stream()
                    .filter(appointment -> appointmentIds.contains(appointment.getId()))
                    .collect(java.util.stream.Collectors.toMap(Appointment::getId, Appointment::getExchangeId));
        }
    }

    private static final class RecordingPostLockRepository implements PostLockRepository {
        private final List<List<Long>> calls = new ArrayList<>();
        @Override public void lockAll(Collection<Long> postIds) {
            calls.add(postIds.stream().distinct().sorted().toList());
        }
    }

    private static final class RecordingPostPort implements PostPort {
        private List<Long> released = List.of();
        private List<Long> completed = List.of();
        @Override public Optional<PostInfo> findById(Long postId) { return Optional.empty(); }
        @Override public List<PostInfo> findAllByIds(List<Long> postIds) { return List.of(); }
        @Override public void reserve(List<Long> postIds) { throw new UnsupportedOperationException(); }
        @Override public void complete(List<Long> postIds) { completed = List.copyOf(postIds); }
        @Override public void release(List<Long> postIds) { released = List.copyOf(postIds); }
        @Override public void completeDirectly(Long postId, Long requesterId) { throw new UnsupportedOperationException(); }
    }

    private static final class RecordingEventPublisher implements ApplicationEventPublisher {
        private final List<Object> events = new ArrayList<>();
        @Override public void publishEvent(Object event) { events.add(event); }
    }
}
