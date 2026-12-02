package com.ject.notification.infrastructure.persistence.entity;

import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "notification_history")
public class NotificationJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receiver_id", nullable = false, updatable = false)
    private Long receiverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 50)
    private NotificationType type;

    @Column(name = "title", nullable = false, updatable = false, length = 100)
    private String title;

    @Column(name = "body", nullable = false, updatable = false, length = 300)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", updatable = false, length = 20)
    private NotificationTargetType targetType;

    @Column(name = "target_id", updatable = false)
    private Long targetId;

    @Column(name = "read_at")
    private Instant readAt;

    /** 같은 결과의 중복 저장을 막는 멱등 키, 없으면 null (#222) */
    @Column(name = "notification_key", updatable = false, length = 100)
    private String notificationKey;

    protected NotificationJpaEntity() {
    }

    public NotificationJpaEntity(Long receiverId, NotificationType type, String title, String body,
                                 NotificationTargetType targetType, Long targetId, String notificationKey) {
        this.receiverId = receiverId;
        this.type = type;
        this.title = title;
        this.body = body;
        this.targetType = targetType;
        this.targetId = targetId;
        this.notificationKey = notificationKey;
    }

    public Long getId() {
        return id;
    }

    public Long getReceiverId() {
        return receiverId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public NotificationTargetType getTargetType() {
        return targetType;
    }

    public Long getTargetId() {
        return targetId;
    }

    public Instant getReadAt() {
        return readAt;
    }

    /** 멱등 키가 없는 알림이면 null (#222) */
    public String getNotificationKey() {
        return notificationKey;
    }
}
