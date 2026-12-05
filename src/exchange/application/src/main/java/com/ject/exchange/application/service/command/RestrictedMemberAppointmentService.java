package com.ject.exchange.application.service.command;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RestrictedMemberAppointmentService {

    private static final EnumSet<AppointmentStatus> CONFIRMED_STATUS = EnumSet.of(AppointmentStatus.CONFIRMED);

    private final AppointmentRepository appointmentRepository;
    private final PostLockRepository postLockRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 제한 회원이 참여한 CONFIRMED 약속을 제한 사유로 취소한다 (#306)
     * AFTER_COMMIT 리스너에서 호출되어 참여할 활성 트랜잭션이 없으므로 REQUIRES_NEW로 새 트랜잭션을 연다
     * @param memberId 제한된 회원 id
     * @param restrictedAt 회원 제한이 확정된 시각
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelConfirmedAppointments(Long memberId, Instant restrictedAt) {
        List<Long> candidateIds = appointmentRepository.findIdsByMemberIdAndStatuses(memberId, CONFIRMED_STATUS);
        for (Long appointmentId : candidateIds) {
            cancelIfStillConfirmed(appointmentId, memberId, restrictedAt);
        }
    }

    /**
     * 글 잠금 → 약속 행 잠금 순서로 후보를 다시 읽어, 그 사이 상태가 바뀌었거나 대상이 아니면 건너뛴다 (application 규약 "동시 변경 보호")
     */
    private void cancelIfStillConfirmed(Long appointmentId, Long memberId, Instant restrictedAt) {
        List<Long> postIds = appointmentRepository.findPostIdsOf(appointmentId);
        postLockRepository.lockAll(postIds);
        Optional<Appointment> locked = appointmentRepository.findByIdForUpdate(appointmentId);
        if (locked.isEmpty()) {
            return;
        }
        Appointment appointment = locked.get();
        if (!isParticipant(appointment, memberId)) {
            return;
        }
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            return;
        }
        Appointment canceled = appointment.cancelByMemberRestriction(memberId, restrictedAt);
        appointmentRepository.save(canceled);
        eventPublisher.publishEvent(new AppointmentCanceled(appointmentId, appointment.getExchangeId(), postIds,
                AppointmentCancellationSource.DIRECT, restrictedAt));
    }

    private boolean isParticipant(Appointment appointment, Long memberId) {
        return appointment.getProposerUserId().equals(memberId)
                || appointment.getReceiverUserId().equals(memberId);
    }
}
