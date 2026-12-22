package com.ject.exchange.application.scheduler;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.service.command.AutoCompleteAppointmentService;
import com.ject.exchange.application.service.command.OpenExchangeConfirmationService;
import com.ject.exchange.domain.repository.AppointmentAutoCompletionCandidateRepository;
import com.ject.exchange.domain.repository.AppointmentConfirmationCandidateRepository;
import com.ject.exchange.domain.repository.AppointmentProposalExpirationCandidateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AutoCompleteAppointmentJobTest {

    private static final Instant NOW = Instant.parse("2026-12-03T00:00:00Z");

    @Test
    @DisplayName("후보 한 건이 실패해도 같은 배치의 다음 약속을 계속 처리한다")
    void run_oneCandidateFails_continuesRemainingCandidates() {
        List<Long> processedIds = new ArrayList<>();
        AppointmentAutoCompletionCandidateRepository candidateRepository = (now, limit) -> {
            assertEquals(NOW, now);
            assertEquals(100, limit);
            return List.of(1L, 2L, 3L);
        };
        AutoCompleteAppointmentService service = new AutoCompleteAppointmentService(
                null, null, null, null, null, null) {
            @Override
            public boolean autoCompleteIfDue(Long appointmentId) {
                processedIds.add(appointmentId);
                if (appointmentId == 2L) {
                    throw new IllegalStateException("두 번째 후보 처리 실패");
                }
                return true;
            }
        };
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        AutoCompleteAppointmentJob job = new AutoCompleteAppointmentJob(candidateRepository, service, serviceTime);

        job.run();

        assertEquals(List.of(1L, 2L, 3L), processedIds);
    }

    @Test
    @DisplayName("만료 후보 한 건이 실패해도 같은 배치의 다음 제안을 계속 처리한다")
    void expireRun_oneCandidateFails_continuesRemainingCandidates() {
        List<Long> processedIds = new ArrayList<>();
        AppointmentProposalExpirationCandidateRepository candidateRepository = (now, limit) -> {
            assertEquals(NOW, now);
            assertEquals(100, limit);
            return List.of(1L, 2L, 3L);
        };
        com.ject.exchange.application.service.command.ExpireAppointmentProposalService service =
                new com.ject.exchange.application.service.command.ExpireAppointmentProposalService(
                        null, null, null, null) {
                    @Override
                    public boolean expireIfDue(Long appointmentId) {
                        processedIds.add(appointmentId);
                        if (appointmentId == 2L) {
                            throw new IllegalStateException("두 번째 후보 처리 실패");
                        }
                        return true;
                    }
                };
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        ExpireAppointmentProposalJob job = new ExpireAppointmentProposalJob(
                candidateRepository, service, serviceTime);

        job.run();

        assertEquals(List.of(1L, 2L, 3L), processedIds);
    }

    @Test
    @DisplayName("교환 확인 개시 후보 한 건이 실패해도 다음 후보를 계속 처리한다")
    void run_oneConfirmationCandidateFails_continuesRemainingCandidates() {
        List<Long> processedIds = new ArrayList<>();
        AppointmentConfirmationCandidateRepository candidateRepository = (now, limit) -> {
            assertEquals(NOW, now);
            assertEquals(100, limit);
            return List.of(1L, 2L, 3L);
        };
        OpenExchangeConfirmationService service = new OpenExchangeConfirmationService(null, null, null) {
            @Override
            public boolean openIfDue(Long appointmentId) {
                processedIds.add(appointmentId);
                if (appointmentId == 2L) {
                    throw new IllegalStateException("두 번째 후보 처리 실패");
                }
                return true;
            }
        };
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        OpenExchangeConfirmationJob job = new OpenExchangeConfirmationJob(candidateRepository, service, serviceTime);

        job.run();

        assertEquals(List.of(1L, 2L, 3L), processedIds);
    }
}
