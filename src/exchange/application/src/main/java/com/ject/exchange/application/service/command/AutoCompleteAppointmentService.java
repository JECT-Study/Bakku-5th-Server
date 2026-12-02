package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.ExchangeRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 기한이 지난 무응답 확정 약속 한 건을 자동 완료한다. 글 잠금 → 약속 행 잠금 순서로 {@link RespondConfirmationHandler}와
 * 같은 동시 변경 보호를 쓰고, 잠금 뒤 다시 검증해 사용자 응답과의 경합에서 응답을 우선한다 (F-03-1, #249)
 */
@Service
@RequiredArgsConstructor
public class AutoCompleteAppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ExchangeRepository exchangeRepository;
    private final PostLockRepository postLockRepository;
    private final PostPort postPort;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 배치 한 건을 처리한다. 잠금 뒤 자동 완료 대상이 아니면(이미 응답·취소·완료됐거나 기한 전이면) 조용히
     * no-op으로 false를 반환한다. 이 트랜잭션은 다른 후보의 처리와 독립적이어야 하므로 REQUIRES_NEW로 격리한다
     * @return 이번 호출로 실제 자동 완료했으면 true
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean autoCompleteIfDue(Long appointmentId) {
        List<Long> postIds = appointmentRepository.findPostIdsOf(appointmentId);
        postLockRepository.lockAll(postIds);
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.APPOINTMENT_NOT_FOUND));
        Instant now = serviceTime.now();
        if (!appointment.isAutoCompletableAt(now)) {
            return false;
        }
        Exchange exchange = exchangeRepository.findById(appointment.getExchangeId())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.EXCHANGE_NOT_FOUND));
        exchange.validateActive();

        Appointment completed = appointment.autoComplete(now);
        // post 요청이 실패하면 약속도 완료되지 않아야 하므로 저장보다 먼저 요청한다 (RespondConfirmationHandler와 같음)
        exchangeRepository.save(exchange.complete(now));
        postPort.complete(postIds);
        eventPublisher.publishEvent(new ExchangeCompleted(completed.getId(),
                List.of(completed.getProposerUserId(), completed.getReceiverUserId()), true));
        eventPublisher.publishEvent(new ExchangeTimelineCompleted(completed.getId(), exchange.getId(), postIds,
                true, now));
        appointmentRepository.save(completed);
        return true;
    }
}
