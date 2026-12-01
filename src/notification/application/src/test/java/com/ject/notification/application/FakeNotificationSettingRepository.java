package com.ject.notification.application;

import com.ject.notification.application.port.NotificationSettingRepository;
import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class FakeNotificationSettingRepository implements NotificationSettingRepository {

    private final Map<String, NotificationSetting> settings = new LinkedHashMap<>();
    private long sequence = 0L;
    private Instant changedAt;

    /**
     * 저장된 설정이 돌려주는 변경 일시. 저장 시각을 그대로 쓰는 실제 구현을 흉내 낸다.
     */
    void changedAt(Instant changedAt) {
        this.changedAt = changedAt;
    }

    void save(Long memberId, NotificationSettingType type, boolean enabled) {
        settings.put(key(memberId, type),
                NotificationSetting.restore(++sequence, memberId, type, enabled, changedAt));
    }

    @Override
    public List<NotificationSetting> findAllByMemberId(Long memberId) {
        return settings.values().stream()
                .filter(setting -> setting.getMemberId().equals(memberId))
                .toList();
    }

    @Override
    public Optional<NotificationSetting> findByMemberIdAndType(Long memberId, NotificationSettingType type) {
        return Optional.ofNullable(settings.get(key(memberId, type)));
    }

    @Override
    public NotificationSetting save(NotificationSetting setting) {
        NotificationSetting saved = NotificationSetting.restore(
                setting.getId() == null ? ++sequence : setting.getId(), setting.getMemberId(), setting.getType(),
                setting.isEnabled(), changedAt);
        settings.put(key(setting.getMemberId(), setting.getType()), saved);
        return saved;
    }

    @Override
    public List<Long> findDisabledMemberIds(NotificationSettingType type, List<Long> memberIds) {
        List<Long> disabled = new ArrayList<>();
        for (Long memberId : memberIds) {
            NotificationSetting setting = settings.get(key(memberId, type));
            if (setting != null && !setting.isEnabled()) {
                disabled.add(memberId);
            }
        }
        return disabled;
    }

    private static String key(Long memberId, NotificationSettingType type) {
        return memberId + ":" + type;
    }
}
