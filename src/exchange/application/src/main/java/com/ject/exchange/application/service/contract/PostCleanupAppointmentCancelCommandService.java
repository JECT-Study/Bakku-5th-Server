package com.ject.exchange.application.service.contract;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.exchange.application.contract.PostCleanupAppointmentCancelCommand;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;

/**
 * #245 게시글 단위 진행 약속 시스템 취소. 게시글 ID 하나로 대상 글 또는 선택된 첨부 글로 연결된 진행 중
 * (PROPOSED·CONFIRMED) 약속만 동시성 안전하게 취소한다
 */
@Service
@RequiredArgsConstructor
public class PostCleanupAppointmentCancelCommandService implements PostCleanupAppointmentCancelCommand {

    private static final EnumSet<AppointmentStatus> ACTIVE_STATUSES =
            EnumSet.of(AppointmentStatus.PROPOSED, AppointmentStatus.CONFIRMED);

    private final AppointmentRepository appointmentRepository;
    private final PostLockRepository postLockRepository;
    private final PostPort postPort;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void cancel(Long postId, Instant canceledAt) {
        List<Long> candidateIds = appointmentRepository.findIdsByPostIdAndStatuses(postId, ACTIVE_STATUSES);
        for (Long appointmentId : candidateIds) {
            cancelIfStillActive(appointmentId, postId, canceledAt);
        }
    }

    /**
     * 글 잠금 → 약속 행 잠금 순서로 후보를 다시 읽어, 그 사이 상태가 바뀌었거나 요청 게시글과 더 이상 연결되지
     * 않으면 건너뛴다 (application 규약 "동시 변경 보호")
     */
    private void cancelIfStillActive(Long appointmentId, Long postId, Instant canceledAt) {
        List<Long> relatedPostIds = appointmentRepository.findPostIdsOf(appointmentId);
        postLockRepository.lockAll(relatedPostIds);
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElse(null);
        if (appointment == null) {
            return;
        }
        if (!relatedPostIds.contains(postId) || !ACTIVE_STATUSES.contains(appointment.getStatus())) {
            return;
        }
        AppointmentStatus statusBeforeCancel = appointment.getStatus();
        Appointment canceled = appointment.cancelForPostCleanup(canceledAt);
        // 확정 약속만 예약중이던 글이 있어, 저장보다 먼저 해제를 요청해 거부되면 취소 자체가 롤백되게 한다
        if (statusBeforeCancel == AppointmentStatus.CONFIRMED) {
            postPort.release(relatedPostIds);
        }
        appointmentRepository.save(canceled);
        publishResolutionEvent(appointmentId, appointment.getExchangeId(), statusBeforeCancel, relatedPostIds,
                canceledAt);
    }

    /**
     * 실제 전이가 일어난 약속마다 상태별 의미 이벤트를 정확히 한 번 발행한다. PROPOSED는 기존 제안 카드 종료
     * 경로(AppointmentProposalResolved)를, CONFIRMED는 게시글 정리 원인을 나타내는 source로 기존 확정 약속
     * 취소 흐름(AppointmentCanceled)을 재사용한다 (#245)
     */
    private void publishResolutionEvent(Long appointmentId, Long exchangeId, AppointmentStatus statusBeforeCancel,
                                        List<Long> relatedPostIds, Instant canceledAt) {
        if (statusBeforeCancel == AppointmentStatus.PROPOSED) {
            eventPublisher.publishEvent(new AppointmentProposalResolved(appointmentId, exchangeId,
                    AppointmentProposalResolution.WITHDRAWN, canceledAt));
            return;
        }
        eventPublisher.publishEvent(new AppointmentCanceled(appointmentId, exchangeId, relatedPostIds,
                AppointmentCancellationSource.POST_CLEANUP, canceledAt));
    }
}
