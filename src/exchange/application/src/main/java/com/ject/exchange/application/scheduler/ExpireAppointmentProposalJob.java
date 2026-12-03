package com.ject.exchange.application.scheduler;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.service.command.ExpireAppointmentProposalService;
import com.ject.exchange.domain.repository.AppointmentProposalExpirationCandidateRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 1분마다 만료 기한이 지난 약속 제안 후보를 찾아 한 건씩 만료한다. 반복 실행 멱등성과 부분 실패 격리는
 * {@link AutoCompleteAppointmentJob}과 같은 방식이다 (AC-9, AC-11, E-10-1, #261)
 */
@Component
@RequiredArgsConstructor
public class ExpireAppointmentProposalJob {

    /** 한 번에 잡는 후보 수 */
    private static final int BATCH_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(ExpireAppointmentProposalJob.class);

    private final AppointmentProposalExpirationCandidateRepository candidateRepository;
    private final ExpireAppointmentProposalService expireAppointmentProposalService;
    private final ServiceTime serviceTime;

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        List<Long> candidateIds = candidateRepository.findDueIds(serviceTime.now(), BATCH_SIZE);
        for (Long appointmentId : candidateIds) {
            try {
                expireAppointmentProposalService.expireIfDue(appointmentId);
            } catch (RuntimeException e) {
                log.error("약속 제안 만료 처리 실패. appointmentId={}", appointmentId, e);
            }
        }
    }
}
