package com.ject.notification.application.port;

import com.ject.common.event.notification.NotificationTargetType;
import com.ject.notification.domain.domain.Notification;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository {

    void saveAll(List<Notification> notifications);

    /**
     * 알림 멱등 키 · 받는 사람 조합이 이미 저장되어 있으면 건너뛰고, 새로 저장된 건만 돌려준다.
     * 멱등 키가 없는 알림은 항상 새로 저장한다. 호출부는 반환값으로 수신자별 신규 저장 여부를 판정해 푸시 대상을 정한다 (#222)
     * <p>
     * 기본 구현은 (notification_key, receiver_id) unique 제약이 아직 없어 멱등 판정 없이 그대로 저장한다.
     * 제약이 생기면 이 기본 구현을 실제 멱등 저장으로 대체한다.
     *
     * @return 이번에 새로 저장된 알림만. 받는 사람 순서를 보존한다
     */
    default List<Notification> saveNewByNotificationKey(List<Notification> notifications) {
        saveAll(notifications);
        return List.copyOf(notifications);
    }

    /**
     * 받은 사람의 알림을 최신순(id 내림차순)으로 가져온다.
     *
     * @param createdFrom 이 시각 이후에 받은 알림만
     * @param cursorId    이 id보다 작은 알림만, 첫 페이지면 null
     */
    List<Notification> findPage(Long receiverId, Instant createdFrom, Long cursorId, int limit);

    /**
     * @param createdFrom 이 시각 이후에 받은 알림만
     */
    long countUnread(Long receiverId, Instant createdFrom);

    /**
     * 안 읽은 알림 하나를 읽음으로 바꾼다.
     *
     * @return 바꿨으면 true, 없거나 이미 읽었으면 false
     */
    boolean markRead(Long notificationId, Long receiverId, Instant readAt, Instant createdFrom);

    boolean exists(Long notificationId, Long receiverId, Instant createdFrom);

    /**
     * @return 이번에 읽음으로 바꾼 수
     */
    long markAllRead(Long receiverId, Instant readAt, Instant createdFrom);

    /**
     * 보관 기간이 지난 알림을 지운다 (X-01-1).
     *
     * @param createdBefore 이 시각 전에 받은 알림을 지움
     * @param limit         한 번에 지우는 수. 한 번에 잠그는 행을 제한한다
     * @return 이번에 지운 수
     */
    long deleteOlderThan(Instant createdBefore, int limit);

    /**
     * 받은 사람의 알림 중 이동 대상이 같은 알림을 모두 지운다. 채팅방을 나가면 그 방 알림을 지우는 데 쓴다 (X-01-1).
     * 보관 기간은 보지 않는다. 기간이 지난 알림은 어차피 목록에 나오지 않고 배치가 지운다.
     *
     * @return 이번에 지운 수
     */
    long deleteByTarget(Long receiverId, NotificationTargetType targetType, Long targetId);
}
