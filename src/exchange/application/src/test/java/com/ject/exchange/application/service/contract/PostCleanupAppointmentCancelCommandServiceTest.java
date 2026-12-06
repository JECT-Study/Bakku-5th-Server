package com.ject.exchange.application.service.contract;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.application.port.PostStatusRejectedException;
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
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
class PostCleanupAppointmentCancelCommandServiceTest {

    private static final Instant CANCELED_AT = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-03T03:00:00Z");
    private static final Instant CONFIRMED_AT = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant CREATED_AT = Instant.parse("2026-11-30T03:00:00Z");
    private static final Long TARGET_POST_ID = 21L;
    private static final Long SOURCE_POST_ID = 31L;
    private static final Place PLACE = new Place("홍대입구역", "서울 마포구", 37.5571, 126.9245);

    private RecordingAppointmentRepository appointmentRepository;
    private RecordingPostLockRepository postLockRepository;
    private RecordingPostPort postPort;
    private List<Object> events;
    private PostCleanupAppointmentCancelCommandService service;

    @BeforeEach
    void setUp() {
        appointmentRepository = new RecordingAppointmentRepository();
        postLockRepository = new RecordingPostLockRepository(appointmentRepository);
        postPort = new RecordingPostPort();
        events = new ArrayList<>();
        service = new PostCleanupAppointmentCancelCommandService(
                appointmentRepository, postLockRepository, postPort, events::add);
    }

    @Test
    @DisplayName("연결된 진행 약속이 없으면 잠금·저장·게시글 해제·이벤트가 없다")
    void cancel_withoutActiveAppointment_doesNothing() {
        service.cancel(TARGET_POST_ID, CANCELED_AT);

        assertTrue(postLockRepository.calls.isEmpty());
        assertEquals(0, appointmentRepository.saveCount);
        assertTrue(postPort.releaseRequests.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("대상 글의 제안·확정 약속을 ID 순으로 잠가 취소하고 상태별 후속 처리한다")
    void cancel_targetPost_cancelsInIdOrderAndPublishesSemanticEvents() {
        appointmentRepository.preload(appointment(4L, 12L, AppointmentStatus.CONFIRMED),
                List.of(TARGET_POST_ID, SOURCE_POST_ID));
        appointmentRepository.preload(appointment(3L, 11L, AppointmentStatus.PROPOSED),
                List.of(TARGET_POST_ID));

        service.cancel(TARGET_POST_ID, CANCELED_AT);

        assertEquals(AppointmentStatus.CANCELED, appointmentRepository.findById(3L).orElseThrow().getStatus());
        assertEquals(AppointmentStatus.CANCELED, appointmentRepository.findById(4L).orElseThrow().getStatus());
        assertEquals(List.of(List.of(TARGET_POST_ID), List.of(TARGET_POST_ID, SOURCE_POST_ID)),
                postLockRepository.calls);
        assertEquals(List.of(0, 1), postLockRepository.lockedLookupCountsAtLock);
        assertEquals(List.of(List.of(TARGET_POST_ID, SOURCE_POST_ID)), postPort.releaseRequests);
        assertEquals(List.of(
                new AppointmentProposalResolved(3L, 11L, AppointmentProposalResolution.WITHDRAWN, CANCELED_AT),
                new AppointmentCanceled(4L, 12L, List.of(TARGET_POST_ID, SOURCE_POST_ID),
                        AppointmentCancellationSource.POST_CLEANUP, CANCELED_AT)), events);
    }

    @Test
    @DisplayName("선택된 첨부 글로 연결된 약속은 찾고 선택되지 않은 첨부 글은 찾지 않는다")
    void findIdsByPost_selectedSourceOnly() {
        appointmentRepository.preload(appointment(3L, 11L, AppointmentStatus.PROPOSED),
                List.of(TARGET_POST_ID, SOURCE_POST_ID));

        assertEquals(List.of(3L), appointmentRepository.findIdsByPostIdAndStatuses(
                SOURCE_POST_ID, Set.of(AppointmentStatus.PROPOSED, AppointmentStatus.CONFIRMED)));
        assertTrue(appointmentRepository.findIdsByPostIdAndStatuses(
                99L, Set.of(AppointmentStatus.PROPOSED, AppointmentStatus.CONFIRMED)).isEmpty());
    }

    @Test
    @DisplayName("같은 게시글 취소를 반복하면 두 번째 호출은 저장·해제·이벤트를 만들지 않는다")
    void cancel_repeatedRequest_isIdempotent() {
        appointmentRepository.preload(appointment(4L, 12L, AppointmentStatus.CONFIRMED),
                List.of(TARGET_POST_ID, SOURCE_POST_ID));

        service.cancel(TARGET_POST_ID, CANCELED_AT);
        service.cancel(TARGET_POST_ID, CANCELED_AT);

        assertEquals(1, appointmentRepository.saveCount);
        assertEquals(1, postPort.releaseRequests.size());
        assertEquals(1, events.size());
    }

    @Test
    @DisplayName("후보 조회 뒤 약속이 끝났으면 잠금 뒤 저장·해제·이벤트 없이 건너뛴다")
    void cancel_staleCandidate_skipsAfterLock() {
        appointmentRepository.preload(appointment(5L, 13L, AppointmentStatus.CANCELED),
                List.of(TARGET_POST_ID));
        appointmentRepository.scriptedCandidates = List.of(5L);

        service.cancel(TARGET_POST_ID, CANCELED_AT);

        assertEquals(List.of(List.of(TARGET_POST_ID)), postLockRepository.calls);
        assertEquals(0, appointmentRepository.saveCount);
        assertTrue(postPort.releaseRequests.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("게시글 해제가 거부되면 확정 약속을 저장하거나 이벤트를 발행하지 않는다")
    void cancel_releaseRejected_doesNotSaveOrPublish() {
        appointmentRepository.preload(appointment(4L, 12L, AppointmentStatus.CONFIRMED),
                List.of(TARGET_POST_ID, SOURCE_POST_ID));
        postPort.rejectedPostId = TARGET_POST_ID;

        assertThrows(PostStatusRejectedException.class, () -> service.cancel(TARGET_POST_ID, CANCELED_AT));

        assertEquals(AppointmentStatus.CONFIRMED, appointmentRepository.findById(4L).orElseThrow().getStatus());
        assertEquals(0, appointmentRepository.saveCount);
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("게시글 정리 취소 공개 계약은 트랜잭션 경계를 가진다")
    void cancel_isTransactional() throws NoSuchMethodException {
        Method method = PostCleanupAppointmentCancelCommandService.class
                .getDeclaredMethod("cancel", Long.class, Instant.class);

        assertNotNull(method.getAnnotation(Transactional.class));
    }

    private static Appointment appointment(Long id, Long exchangeId, AppointmentStatus status) {
        return Appointment.of(id, exchangeId, 100L, 200L, status,
                new AppointmentTime(AppointmentTimeType.SCHEDULED, SCHEDULED_AT), PLACE,
                new AppointmentItemIds(List.of(41L)), null, 30, 30,
                status == AppointmentStatus.PROPOSED ? null : CONFIRMED_AT,
                null, List.of(), CREATED_AT, CREATED_AT, null, null);
    }

    private static final class RecordingAppointmentRepository implements AppointmentRepository {
        private final Map<Long, Appointment> store = new LinkedHashMap<>();
        private final Map<Long, List<Long>> postIds = new LinkedHashMap<>();
        private List<Long> scriptedCandidates;
        private int saveCount;
        private int lockedLookupCount;

        void preload(Appointment appointment, List<Long> relatedPostIds) {
            store.put(appointment.getId(), appointment);
            postIds.put(appointment.getId(), List.copyOf(relatedPostIds));
        }

        @Override public Appointment save(Appointment appointment) { saveCount++; store.put(appointment.getId(), appointment); return appointment; }
        @Override public Optional<Appointment> findById(Long id) { return Optional.ofNullable(store.get(id)); }
        @Override public List<Appointment> findAllByExchangeId(Long exchangeId) { return List.of(); }
        @Override public boolean existsPendingProposalOnPost(Long postId, Long excludedExchangeId, Instant now) { return false; }
        @Override public Optional<Appointment> findByIdForUpdate(Long id) { lockedLookupCount++; return findById(id); }
        @Override public List<Long> findPostIdsOf(Long appointmentId) { return postIds.getOrDefault(appointmentId, List.of()); }
        @Override public Set<Long> findPostIdsBoundBy(Collection<Long> postIds, AppointmentStatus status, Long excludedExchangeId) { return Set.of(); }
        @Override public List<Appointment> findPendingProposalsInvolving(Collection<Long> postIds, Long excludedExchangeId, Instant now) { return List.of(); }
        @Override public int countConfirmedByMemberId(Long memberId) { return 0; }
        @Override public List<Long> findIdsByMemberIdAndStatuses(Long memberId, Collection<AppointmentStatus> statuses) { return List.of(); }
        @Override public Optional<Long> findConfirmedIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public Map<Long, Long> findExchangeIdsByAppointmentIdIn(Collection<Long> appointmentIds) { return Map.of(); }
        @Override public List<Long> findIdsByPostIdAndStatuses(Long postId, Collection<AppointmentStatus> statuses) {
            if (scriptedCandidates != null) return scriptedCandidates;
            return store.values().stream()
                    .filter(appointment -> statuses.contains(appointment.getStatus()))
                    .filter(appointment -> postIds.getOrDefault(appointment.getId(), List.of()).contains(postId))
                    .map(Appointment::getId).sorted().toList();
        }
    }

    private static final class RecordingPostLockRepository implements PostLockRepository {
        private final RecordingAppointmentRepository appointments;
        private final List<List<Long>> calls = new ArrayList<>();
        private final List<Integer> lockedLookupCountsAtLock = new ArrayList<>();
        private RecordingPostLockRepository(RecordingAppointmentRepository appointments) { this.appointments = appointments; }
        @Override public void lockAll(Collection<Long> postIds) {
            calls.add(postIds.stream().distinct().sorted().toList());
            lockedLookupCountsAtLock.add(appointments.lockedLookupCount);
        }
    }

    private static final class RecordingPostPort implements PostPort {
        private final List<List<Long>> releaseRequests = new ArrayList<>();
        private Long rejectedPostId;
        @Override public Optional<PostInfo> findById(Long postId) { return Optional.empty(); }
        @Override public List<PostInfo> findAllByIds(List<Long> postIds) { return List.of(); }
        @Override public void reserve(List<Long> postIds) { throw new UnsupportedOperationException(); }
        @Override public void complete(List<Long> postIds) { throw new UnsupportedOperationException(); }
        @Override public void release(List<Long> postIds) {
            releaseRequests.add(List.copyOf(postIds));
            if (rejectedPostId != null && postIds.contains(rejectedPostId)) {
                throw new PostStatusRejectedException(rejectedPostId);
            }
        }
        @Override public void completeDirectly(Long postId, Long requesterId) { throw new UnsupportedOperationException(); }
    }
}
