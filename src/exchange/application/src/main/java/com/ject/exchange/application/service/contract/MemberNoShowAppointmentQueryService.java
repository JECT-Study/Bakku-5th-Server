package com.ject.exchange.application.service.contract;

import com.ject.exchange.application.contract.MemberNoShowAppointment;
import com.ject.exchange.application.contract.MemberNoShowAppointmentQuery;
import com.ject.exchange.domain.domain.appointment.NoShowAppointment;
import com.ject.exchange.domain.repository.NoShowAppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MemberNoShowAppointmentQueryService implements MemberNoShowAppointmentQuery {

    private final NoShowAppointmentRepository noShowAppointmentRepository;

    @Override
    @Transactional(readOnly = true)
    public List<MemberNoShowAppointment> findReportedAgainst(Long memberId) {
        return toContract(noShowAppointmentRepository.findReportedAgainst(memberId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberNoShowAppointment> findByIds(Long memberId, Collection<Long> appointmentIds) {
        return toContract(noShowAppointmentRepository.findByIds(memberId, appointmentIds));
    }

    private static List<MemberNoShowAppointment> toContract(List<NoShowAppointment> appointments) {
        return appointments.stream()
                .map(appointment -> new MemberNoShowAppointment(appointment.appointmentId(),
                        appointment.counterpartId(), appointment.scheduledAt(), appointment.placeName(),
                        appointment.reportedAt()))
                .toList();
    }
}
