package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.event.AppointmentProposalExpired;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 만료 기한이 지난 약속 제안 한 건을 만료한다. 글 잠금 → 약속 행 잠금 → 재검증 순서는
 * {@link AutoCompleteAppointmentService}와 같다 (AC-4, AC-5, AC-9, AC-10, E-10-1, #261)
 */
@Service
@RequiredArgsConstructor
public class ExpireAppointmentProposalService {

    private final AppointmentRepository appointmentRepository;
    private final PostLockRepository postLockRepository;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 후보 한 건을 처리한다. 다른 후보의 처리와 독립적이어야 하므로 REQUIRES_NEW로 격리한다
     * @return 이번 호출로 실제 만료했으면 true
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireIfDue(Long appointmentId) {
        List<Long> postIds = appointmentRepository.findPostIdsOf(appointmentId);
        postLockRepository.lockAll(postIds);
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.APPOINTMENT_NOT_FOUND));
        Instant now = serviceTime.now();
        if (!appointment.isExpirableAt(now)) {
            return false;
        }
        Appointment expired = appointment.expire(now);
        appointmentRepository.save(expired);
        eventPublisher.publishEvent(new AppointmentProposalExpired(expired.getId(), expired.getExchangeId(), now));
        return true;
    }
}
