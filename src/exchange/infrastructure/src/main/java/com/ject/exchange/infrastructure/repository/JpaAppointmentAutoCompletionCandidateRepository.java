package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.AppointmentAutoCompletionCandidateRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaAppointmentAutoCompletionCandidateRepository implements AppointmentAutoCompletionCandidateRepository {

    private final AppointmentEntityRepository appointmentEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public List<Long> findDueIds(Instant now, int limit) {
        // 질문 개시 시각 기준 자동 완료 총 지연(30분 + 3일)이 지났으면 scheduledAt · confirmedAt이 이 시각 이전이다
        Instant deadline = now.minus(Appointment.autoCompletionTotalDelay());
        return appointmentEntityRepository.findAutoCompletionCandidateIds(AppointmentStatus.CONFIRMED, deadline,
                PageRequest.of(0, limit));
    }
}
