package com.ject.notification.infrastructure.persistence.entity;

import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 저장은 키 · 받는 사람 기준 교체가 필요해 네이티브 쿼리로 하고, 이 엔티티는 조회 · 삭제에만 쓴다.
 */
@Entity
@Table(name = "notification_scheduled")
public class ScheduledNotificationJpaEntity extends BaseEntity {

    @Id
    private Long id;

    @Column(name = "schedule_key", length = 100)
    private String scheduleKey;

    @Column(name = "receiver_id", nullable = false)
    private Long receiverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private NotificationType type;

    @Column(name = "sender_id")
    private Long senderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", length = 20)
    private NotificationTargetType targetType;

    @Column(name = "target_id")
    private Long targetId;

    /** 문구용 값 (JSON) */
    @Column(name = "params", nullable = false, columnDefinition = "TEXT")
    private String params;

    @Column(name = "fire_at", nullable = false)
    private Instant fireAt;

    /** 발송 시 즉시 알림으로 보존할 멱등 키, 없으면 null (#222) */
    @Column(name = "notification_key", length = 100)
    private String notificationKey;

    /** 이 받는 사람에게 발송 시 푸시까지 보낼지. 분리 이전 기존 행은 기본값 true (#222) */
    @Column(name = "push_allowed", nullable = false)
    private boolean pushAllowed;

    protected ScheduledNotificationJpaEntity() {
    }

    public Long getId() {
        return id;
    }

    public String getScheduleKey() {
        return scheduleKey;
    }

    public Long getReceiverId() {
        return receiverId;
    }

    public NotificationType getType() {
        return type;
    }

    public Long getSenderId() {
        return senderId;
    }

    public NotificationTargetType getTargetType() {
        return targetType;
    }

    public Long getTargetId() {
        return targetId;
    }

    public String getParams() {
        return params;
    }

    public Instant getFireAt() {
        return fireAt;
    }

    /** 멱등 키가 없는 예약이면 null (#222) */
    public String getNotificationKey() {
        return notificationKey;
    }

    /** 이 받는 사람에게 발송 시 푸시까지 보낼지 (#222) */
    public boolean isPushAllowed() {
        return pushAllowed;
    }
}
