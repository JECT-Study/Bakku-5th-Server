package com.ject.notification.infrastructure.persistence.entity;

import com.ject.common.jpa.BaseEntity;
import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification_setting")
public class NotificationSettingJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, updatable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 30)
    private NotificationSettingType type;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    protected NotificationSettingJpaEntity() {
    }

    public NotificationSettingJpaEntity(Long memberId, NotificationSettingType type, boolean enabled) {
        this.memberId = memberId;
        this.type = type;
        this.enabled = enabled;
    }

    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 마지막 변경 일시는 행을 저장한 시각(updated_at)을 그대로 쓴다. 설정을 바꾼 적이 없으면 행 자체가 없다.
     */
    public NotificationSetting toDomain() {
        return NotificationSetting.restore(id, memberId, type, enabled, getUpdatedAt());
    }

    public Long getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
