package com.ject.exchange.application.scheduler;

import com.ject.common.core.time.ServiceTime;
import com.ject.exchange.application.service.command.OpenExchangeConfirmationService;
import com.ject.exchange.domain.repository.AppointmentConfirmationCandidateRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 1분마다 교환 확인 질문을 열 때가 된 약속을 찾아 한 건씩 개시한다. 후보 한 건의 RuntimeException은 로그만 남기고
 * 다음 후보를 계속 처리한다. 개시 이벤트가 실패해도 약속은 상태가 바뀌지 않아 다음 실행에서 같은 후보로
 * 다시 시도된다 (#330)
 */
@Component
@RequiredArgsConstructor
public class OpenExchangeConfirmationJob {

    /** 한 번에 잡는 후보 수 */
    private static final int BATCH_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(OpenExchangeConfirmationJob.class);

    private final AppointmentConfirmationCandidateRepository candidateRepository;
    private final OpenExchangeConfirmationService openExchangeConfirmationService;
    private final ServiceTime serviceTime;

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        List<Long> candidateIds = candidateRepository.findDueIds(serviceTime.now(), BATCH_SIZE);
        for (Long appointmentId : candidateIds) {
            try {
                openExchangeConfirmationService.openIfDue(appointmentId);
            } catch (RuntimeException e) {
                log.error("교환 확인 개시 처리 실패. appointmentId={}", appointmentId, e);
            }
        }
    }
}
