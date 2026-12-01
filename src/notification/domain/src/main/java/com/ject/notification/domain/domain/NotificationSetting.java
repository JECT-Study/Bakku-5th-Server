package com.ject.notification.domain.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * 회원 한 명의 알림 종류 하나에 대한 설정 (NT-6). 저장된 설정이 없으면 켜짐으로 본다.
 */
public class NotificationSetting {

    private final Long id;
    private final Long memberId;
    private final NotificationSettingType type;
    private boolean enabled;
    private final Instant changedAt;

    private NotificationSetting(Long id, Long memberId, NotificationSettingType type, boolean enabled,
                                Instant changedAt) {
        this.id = id;
        this.memberId = Objects.requireNonNull(memberId);
        this.type = Objects.requireNonNull(type);
        this.enabled = enabled;
        this.changedAt = changedAt;
    }

    /**
     * @throws IllegalArgumentException 알림 설정으로 저장하지 않는 종류(마케팅)일 때
     */
    public static NotificationSetting create(Long memberId, NotificationSettingType type, boolean enabled) {
        if (!type.isStored()) {
            throw new IllegalArgumentException("알림 설정으로 저장하지 않는 종류입니다. type=" + type);
        }
        return new NotificationSetting(null, memberId, type, enabled, null);
    }

    public static NotificationSetting restore(Long id, Long memberId, NotificationSettingType type, boolean enabled,
                                              Instant changedAt) {
        return new NotificationSetting(id, memberId, type, enabled, changedAt);
    }

    /**
     * @return 값이 실제로 바뀌었으면 true. 같은 값이면 변경 일시를 바꾸지 않으려고 저장하지 않는다
     */
    public boolean change(boolean enabled) {
        if (this.enabled == enabled) {
            return false;
        }
        this.enabled = enabled;
        return true;
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public NotificationSettingType getType() {
        return type;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 마지막 변경 일시. 한 번도 바꾸지 않았으면 null이다.
     */
    public Instant getChangedAt() {
        return changedAt;
    }
}
