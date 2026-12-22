package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.ExchangeConfirmationOpened;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import com.ject.exchange.domain.repository.AppointmentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 교환 확인 질문을 열 때가 된 약속 한 건에 개시 이벤트를 발행한다. 약속 행을 잠근 뒤 상태와 개시 시각을
 * 다시 확인해, 그 사이 취소·완료됐거나 개시 전인 약속은 조용히 넘어간다 (#330)
 */
@Service
public class OpenExchangeConfirmationService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    public OpenExchangeConfirmationService(AppointmentRepository appointmentRepository, ServiceTime serviceTime,
                                           ApplicationEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.serviceTime = serviceTime;
        this.eventPublisher = eventPublisher;
    }

    /**
     * 배치 한 건을 처리한다. 이 트랜잭션은 다른 후보의 처리와 독립적이어야 하므로 REQUIRES_NEW로 격리한다
     * @return 이번 호출로 실제 개시 이벤트를 발행했으면 true
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean openIfDue(Long appointmentId) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.APPOINTMENT_NOT_FOUND));
        Instant now = serviceTime.now();
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            return false;
        }
        Instant opensAt = appointment.confirmationOpensAt();
        if (opensAt == null || now.isBefore(opensAt)) {
            return false;
        }
        eventPublisher.publishEvent(
                new ExchangeConfirmationOpened(appointment.getId(), appointment.getExchangeId(), now));
        return true;
    }
}
