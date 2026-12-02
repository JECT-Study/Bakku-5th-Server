package com.ject.notification.application.event;

import com.ject.common.event.chat.ChatRoomLeft;
import com.ject.notification.application.service.NotificationCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 채팅방을 나가면 나간 사람의 그 방 알림을 알림 목록에서 지운다 (X-01-1, E-09-1).
 */
@Component
public class ChatRoomLeftListener {

    private static final Logger log = LoggerFactory.getLogger(ChatRoomLeftListener.class);

    private final NotificationCleanupService notificationCleanupService;

    public ChatRoomLeftListener(NotificationCleanupService notificationCleanupService) {
        this.notificationCleanupService = notificationCleanupService;
    }

    /**
     * 나가기 트랜잭션이 커밋된 뒤 지운다. 나가기가 되돌려지면 알림도 그대로 남는다.
     * 실패해도 나가기 응답에는 영향이 없어야 해서 예외는 넘기지 않고 ERROR 로그로 남긴다 (결정 C5).
     * 못 지운 알림은 눌러도 들어갈 수 없는 방으로 가는데, 다시 지울 방법이 없어 보관 기간이 지나면 배치가 정리한다.
     */
    @TransactionalEventListener(fallbackExecution = true)
    public void handle(ChatRoomLeft event) {
        try {
            long deleted = notificationCleanupService.deleteChatRoomNotifications(event.memberId(),
                    event.chatRoomId());
            if (deleted > 0) {
                log.info("나간 채팅방 알림 삭제. memberId={}, chatRoomId={}, deleted={}", event.memberId(),
                        event.chatRoomId(), deleted);
            }
        } catch (RuntimeException e) {
            log.error("나간 채팅방 알림 삭제 실패. memberId={}, chatRoomId={}", event.memberId(), event.chatRoomId(), e);
        }
    }
}
