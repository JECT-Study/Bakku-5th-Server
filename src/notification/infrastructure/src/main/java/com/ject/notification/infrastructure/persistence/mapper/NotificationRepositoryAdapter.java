package com.ject.notification.infrastructure.persistence.mapper;

import com.ject.common.event.notification.NotificationTargetType;
import com.ject.notification.application.port.NotificationRepository;
import com.ject.notification.domain.domain.Notification;
import com.ject.notification.infrastructure.persistence.entity.NotificationJpaEntity;
import com.ject.notification.infrastructure.persistence.repository.NotificationJpaRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public class NotificationRepositoryAdapter implements NotificationRepository {

    private final NotificationJpaRepository notificationJpaRepository;

    public NotificationRepositoryAdapter(NotificationJpaRepository notificationJpaRepository) {
        this.notificationJpaRepository = notificationJpaRepository;
    }

    @Override
    public void saveAll(List<Notification> notifications) {
        notificationJpaRepository.saveAll(notifications.stream()
                .map(NotificationRepositoryAdapter::toEntity)
                .toList());
    }

    /**
     * 받는 사람별로 (notification_key, receiver_id) 충돌 없는 건만 저장한다. 멱등 키가 없으면 항상 새로 저장된다 (#222)
     */
    @Override
    public List<Notification> saveNewByNotificationKey(List<Notification> notifications) {
        return notifications.stream()
                .filter(this::insertIfAbsent)
                .toList();
    }

    private boolean insertIfAbsent(Notification notification) {
        int inserted = notificationJpaRepository.insertIfAbsent(notification.getReceiverId(),
                notification.getType().name(), notification.getTitle(), notification.getBody(),
                notification.getTargetType() == null ? null : notification.getTargetType().name(),
                notification.getTargetId(), notification.getNotificationKey());
        return inserted > 0;
    }

    @Override
    public List<Notification> findPage(Long receiverId, Instant createdFrom, Long cursorId, int limit) {
        Long before = cursorId == null ? Long.MAX_VALUE : cursorId;
        return notificationJpaRepository.findPage(receiverId, before, createdFrom, Limit.of(limit)).stream()
                .map(NotificationRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public long countUnread(Long receiverId, Instant createdFrom) {
        return notificationJpaRepository.countUnread(receiverId, createdFrom);
    }

    @Override
    public boolean markRead(Long notificationId, Long receiverId, Instant readAt, Instant createdFrom) {
        return notificationJpaRepository.markRead(notificationId, receiverId, readAt, createdFrom) > 0;
    }

    @Override
    public boolean exists(Long notificationId, Long receiverId, Instant createdFrom) {
        return notificationJpaRepository.existsByIdAndReceiverIdAndCreatedAtGreaterThanEqual(notificationId,
                receiverId, createdFrom);
    }

    @Override
    public long markAllRead(Long receiverId, Instant readAt, Instant createdFrom) {
        return notificationJpaRepository.markAllRead(receiverId, readAt, createdFrom);
    }

    @Override
    public long deleteOlderThan(Instant createdBefore, int limit) {
        return notificationJpaRepository.deleteOlderThan(createdBefore, limit);
    }

    @Override
    public long deleteByTarget(Long receiverId, NotificationTargetType targetType, Long targetId) {
        return notificationJpaRepository.deleteByTarget(receiverId, targetType, targetId);
    }

    private static NotificationJpaEntity toEntity(Notification notification) {
        return new NotificationJpaEntity(notification.getReceiverId(), notification.getType(),
                notification.getTitle(), notification.getBody(), notification.getTargetType(),
                notification.getTargetId(), notification.getNotificationKey());
    }

    private static Notification toDomain(NotificationJpaEntity entity) {
        return Notification.restore(entity.getId(), entity.getReceiverId(), entity.getType(), entity.getTitle(),
                entity.getBody(), entity.getTargetType(), entity.getTargetId(), entity.getReadAt(),
                entity.getCreatedAt(), entity.getNotificationKey());
    }
}
