package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.NoShowAppointment;
import com.ject.exchange.domain.repository.NoShowAppointmentRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaNoShowAppointmentRepository implements NoShowAppointmentRepository {

    private final AppointmentEntityRepository appointmentEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public List<NoShowAppointment> findReportedAgainst(Long memberId) {
        if (memberId == null) {
            return List.of();
        }
        return appointmentEntityRepository.findNoShowReportedAgainst(memberId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoShowAppointment> findByIds(Long memberId, Collection<Long> appointmentIds) {
        if (memberId == null || appointmentIds == null || appointmentIds.isEmpty()) {
            return List.of();
        }
        return appointmentEntityRepository.findNoShowAppointmentsByIds(memberId, appointmentIds);
    }
}
