package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
class JpaAppointmentProposalExpirationCandidateRepositoryTest {

    @Test
    @DisplayName("PROPOSED이면서 만료 시각 이하인 후보를 요청한 배치 크기로 조회한다")
    void findDueIds_delegatesScalarCandidateQuery() {
        Instant now = Instant.parse("2026-12-03T00:00:00Z");
        List<Object[]> invocations = new ArrayList<>();
        AppointmentEntityRepository entityRepository = (AppointmentEntityRepository) Proxy.newProxyInstance(
                AppointmentEntityRepository.class.getClassLoader(),
                new Class<?>[]{AppointmentEntityRepository.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("findProposalExpirationCandidateIds")) {
                        invocations.add(arguments);
                        return List.of(1L, 2L);
                    }
                    if (method.getName().equals("toString")) {
                        return "AppointmentEntityRepositoryProxy";
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        JpaAppointmentProposalExpirationCandidateRepository repository =
                new JpaAppointmentProposalExpirationCandidateRepository(entityRepository);

        List<Long> result = repository.findDueIds(now, 100);

        assertEquals(List.of(1L, 2L), result);
        assertEquals(1, invocations.size());
        assertEquals(AppointmentStatus.PROPOSED, invocations.getFirst()[0]);
        assertEquals(now, invocations.getFirst()[1]);
        assertEquals(PageRequest.of(0, 100), invocations.getFirst()[2]);
    }
}
