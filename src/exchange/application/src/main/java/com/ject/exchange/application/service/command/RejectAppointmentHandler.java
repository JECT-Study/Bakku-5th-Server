package com.ject.exchange.application.service.command;

import com.ject.common.core.cqrs.command.CommandHandler;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.exchange.application.dto.command.RejectAppointmentCommand;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RejectAppointmentHandler implements CommandHandler<RejectAppointmentCommand, Long> {

    private final AppointmentRepository appointmentRepository;
    private final ExchangeRepository exchangeRepository;
    private final PostLockRepository postLockRepository;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Long handle(RejectAppointmentCommand command) {
        // 다른 방 수락의 자동 거절과 겹쳐도 한쪽 결과가 덮이지 않도록 수락과 같은 글 잠금을 먼저 잡고, 그 뒤에 약속을 처음 읽는다
        List<Long> postIds = appointmentRepository.findPostIdsOf(command.appointmentId());
        postLockRepository.lockAll(postIds);
        Appointment appointment = appointmentRepository.findByIdForUpdate(command.appointmentId())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.APPOINTMENT_NOT_FOUND));
        Exchange exchange = exchangeRepository.findById(appointment.getExchangeId())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.EXCHANGE_NOT_FOUND));
        if (!exchange.isParticipant(command.rejecterId())) {
            throw new ExchangeException(ExchangeErrorCode.NOT_EXCHANGE_PARTICIPANT);
        }
        appointment.validateReceiver(command.rejecterId());
        exchange.validateActive();

        Instant now = serviceTime.now();
        Appointment rejected = appointment.reject(command.rejecterId(), now);
        Appointment saved = appointmentRepository.save(rejected);
        // 제안자에게 APPOINTMENT_REJECTED 알림은 이 이벤트를 받는 AppointmentNotificationEventListener가 보낸다 (#222)
        eventPublisher.publishEvent(new AppointmentProposalResolved(saved.getId(), exchange.getId(),
                AppointmentProposalResolution.REJECTED, now));
        return saved.getId();
    }
}
