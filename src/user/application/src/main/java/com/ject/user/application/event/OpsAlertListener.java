package com.ject.user.application.event;

import com.ject.user.application.port.OpsAlertSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 접수된 신고를 운영자 채널에 알린다 (PM 12/04, 심사 메모 "신고는 24시간 안에 확인").
 * 신고는 이미 커밋된 뒤라 전송이 실패해도 예외를 넘기지 않는다. 전송 실패 로그는 보낸 쪽이 남기고,
 * 여기서는 보낸 쪽이 놓친 예외만 받는다. 비밀값(웹훅 주소)이 섞일 수 있어 예외 메시지는 남기지 않는다.
 */
@Component
public class OpsAlertListener {

    private static final Logger log = LoggerFactory.getLogger(OpsAlertListener.class);

    private final OpsAlertSender opsAlertSender;

    public OpsAlertListener(OpsAlertSender opsAlertSender) {
        this.opsAlertSender = opsAlertSender;
    }

    /**
     * 신고 응답을 외부 전송 때문에 기다리지 않도록 커밋 뒤 다른 스레드에서 보낸다.
     */
    @Async
    @TransactionalEventListener
    public void handle(ReportReceived event) {
        try {
            opsAlertSender.reportReceived(event);
        } catch (RuntimeException e) {
            log.error("운영자 채널 신고 알림 실패. reportId={}, 원인={}", event.reportId(), e.getClass().getSimpleName());
        }
    }
}
