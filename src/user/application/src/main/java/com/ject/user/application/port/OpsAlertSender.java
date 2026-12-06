package com.ject.user.application.port;

import com.ject.user.application.event.ReportReceived;

/**
 * 운영자만 있는 비공개 채널로 운영 알림을 보내는 출력 포트. 구현은 infrastructure가 담당한다 (PM 12/04).
 * 개인정보를 남기지 않기 위해 신고자 · 대상 회원 · 신고 입력 내용 · 대화 내용은 보내지 않는다.
 */
public interface OpsAlertSender {

    /**
     * 신고 접수를 알린다. 보내지 못해도 신고 처리를 막지 않는다.
     */
    void reportReceived(ReportReceived report);
}
