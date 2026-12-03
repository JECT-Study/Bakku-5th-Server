package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.AppointmentProposalExpirationCandidateRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaAppointmentProposalExpirationCandidateRepository
        implements AppointmentProposalExpirationCandidateRepository {

    private final AppointmentEntityRepository appointmentEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public List<Long> findDueIds(Instant now, int limit) {
        return appointmentEntityRepository.findProposalExpirationCandidateIds(AppointmentStatus.PROPOSED, now,
                PageRequest.of(0, limit));
    }
}
