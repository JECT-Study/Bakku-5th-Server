package com.ject.user.application.service;

import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 운영 조치 결과를 회원에게 알린다 (X-01-1 운영 안내). 내 프로필에서 이용 상태 · 경고를 확인하게 보낸다.
 */
@Component
public class OperationNoticeSender {

    private final ApplicationEventPublisher eventPublisher;

    public OperationNoticeSender(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void send(Long memberId, OperationNoticeKind kind) {
        eventPublisher.publishEvent(new NotificationRequested(
                NotificationType.OPERATION_NOTICE,
                List.of(memberId),
                null,
                new NotificationRequested.Target(NotificationTargetType.MY_PROFILE, memberId),
                Map.of(NotificationRequested.OPERATION_NOTICE_KIND, kind.name()),
                null, null));
    }
}
