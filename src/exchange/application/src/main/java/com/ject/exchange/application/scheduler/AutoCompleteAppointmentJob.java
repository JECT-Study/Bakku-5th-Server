package com.ject.exchange.application.scheduler;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.service.command.AutoCompleteAppointmentService;
import com.ject.exchange.domain.repository.AppointmentAutoCompletionCandidateRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 1분마다 자동 완료 기한이 지난 무응답 확정 약속을 찾아 한 건씩 자동 완료한다. 후보 한 건의 RuntimeException은
 * 로그만 남기고 다음 후보를 계속 처리한다(배치 전체를 막지 않는다). 각 후보는 독립된 트랜잭션으로 처리되므로
 * (AutoCompleteAppointmentService) 실패가 다른 후보의 완료를 롤백시키지 않는다 (F-03-1, #249)
 */
@Component
@RequiredArgsConstructor
public class AutoCompleteAppointmentJob {

    /** 한 번에 잡는 후보 수 */
    private static final int BATCH_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(AutoCompleteAppointmentJob.class);

    private final AppointmentAutoCompletionCandidateRepository candidateRepository;
    private final AutoCompleteAppointmentService autoCompleteAppointmentService;
    private final ServiceTime serviceTime;

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        List<Long> candidateIds = candidateRepository.findDueIds(serviceTime.now(), BATCH_SIZE);
        for (Long appointmentId : candidateIds) {
            try {
                autoCompleteAppointmentService.autoCompleteIfDue(appointmentId);
            } catch (RuntimeException e) {
                log.error("자동 완료 처리 실패. appointmentId={}", appointmentId, e);
            }
        }
    }
}
