package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.AppointmentConfirmationCandidateRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaAppointmentConfirmationCandidateRepository implements AppointmentConfirmationCandidateRepository {

    private final AppointmentEntityRepository appointmentEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public List<Long> findDueIds(Instant now, int limit) {
        // 개시 시각은 기준 시각 + 확인 지연이므로, 기준 시각이 now - 지연 이전이면 개시 대상이다
        Instant deadline = now.minus(Appointment.confirmationDelay());
        return appointmentEntityRepository.findConfirmationCandidateIds(AppointmentStatus.CONFIRMED, deadline,
                PageRequest.of(0, limit));
    }
}
