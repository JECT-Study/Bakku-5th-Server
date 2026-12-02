package com.ject.notification.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.notification.application.port.NotificationRepository;
import com.ject.notification.domain.domain.Notification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림 목록에서 지워야 하는 알림 정리 (X-01-1, 결정 C6).
 * 보관 기간(30일)이 지난 알림과, 나간 채팅방의 알림을 지운다.
 * 목록 · 안 읽은 수 · 읽음 처리는 이미 보관 기간으로 걸러서 보여 주므로, 남은 행만 정리한다.
 */
@Service
public class NotificationCleanupService {

    /** 한 번에 지우는 수. 오래 잠그지 않도록 나눠 지운다 */
    public static final int BATCH_SIZE = 500;

    private final NotificationRepository notificationRepository;
    private final ServiceTime serviceTime;

    public NotificationCleanupService(NotificationRepository notificationRepository, ServiceTime serviceTime) {
        this.notificationRepository = notificationRepository;
        this.serviceTime = serviceTime;
    }

    /**
     * 보관 기간이 지난 알림을 {@link #BATCH_SIZE}개까지 지운다.
     *
     * @return 이번에 지운 수
     */
    @Transactional
    public long deleteExpired() {
        return notificationRepository.deleteOlderThan(Notification.visibleFrom(serviceTime.now()), BATCH_SIZE);
    }

    /**
     * 나간 채팅방의 알림을 그 방을 나간 사람의 알림 목록에서 지운다 (X-01-1, E-09-1).
     * 나간 방은 다시 들어올 수 없어서 눌러도 갈 곳이 없다. 남은 사람의 알림은 그대로 둔다.
     *
     * @return 이번에 지운 수
     */
    @Transactional
    public long deleteChatRoomNotifications(Long memberId, Long chatRoomId) {
        return notificationRepository.deleteByTarget(memberId, NotificationTargetType.CHAT_ROOM, chatRoomId);
    }
}
