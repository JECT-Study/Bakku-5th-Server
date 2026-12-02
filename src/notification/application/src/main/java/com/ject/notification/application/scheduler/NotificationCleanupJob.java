package com.ject.notification.application.scheduler;

import com.ject.notification.application.service.NotificationCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 하루에 한 번 보관 기간(30일)이 지난 알림을 지운다 (X-01-1, 결정 C6).
 */
@Component
public class NotificationCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationCleanupJob.class);

    private final NotificationCleanupService notificationCleanupService;

    public NotificationCleanupJob(NotificationCleanupService notificationCleanupService) {
        this.notificationCleanupService = notificationCleanupService;
    }

    /**
     * 사용이 적은 새벽에 돌린다. 한 번에 다 못 지웠으면(BATCH_SIZE만큼 지움) 남은 알림을 이어서 지운다.
     */
    @Scheduled(cron = "0 0 4 * * *", zone = "${app.time-zone}")
    public void run() {
        try {
            long deleted = 0;
            long batch;
            do {
                batch = notificationCleanupService.deleteExpired();
                deleted += batch;
            } while (batch == NotificationCleanupService.BATCH_SIZE);
            if (deleted > 0) {
                log.info("보관 기간이 지난 알림 삭제. deleted={}", deleted);
            }
        } catch (RuntimeException e) {
            log.error("알림 삭제 배치 실패", e);
        }
    }
}
