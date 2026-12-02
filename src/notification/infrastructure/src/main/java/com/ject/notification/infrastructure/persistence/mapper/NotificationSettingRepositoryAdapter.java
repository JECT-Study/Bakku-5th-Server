package com.ject.notification.infrastructure.persistence.mapper;

import com.ject.notification.application.port.NotificationSettingRepository;
import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;
import com.ject.notification.infrastructure.persistence.entity.NotificationSettingJpaEntity;
import com.ject.notification.infrastructure.persistence.repository.NotificationSettingJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class NotificationSettingRepositoryAdapter implements NotificationSettingRepository {

    private final NotificationSettingJpaRepository notificationSettingJpaRepository;

    public NotificationSettingRepositoryAdapter(NotificationSettingJpaRepository notificationSettingJpaRepository) {
        this.notificationSettingJpaRepository = notificationSettingJpaRepository;
    }

    @Override
    public List<NotificationSetting> findAllByMemberId(Long memberId) {
        return notificationSettingJpaRepository.findAllByMemberId(memberId).stream()
                .map(NotificationSettingJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<NotificationSetting> findByMemberIdAndType(Long memberId, NotificationSettingType type) {
        return notificationSettingJpaRepository.findByMemberIdAndType(memberId, type)
                .map(NotificationSettingJpaEntity::toDomain);
    }

    /**
     * 처음 바꾸면 행을 만들고, 이미 있으면 켜짐 여부만 바꾼다.
     */
    @Override
    public NotificationSetting save(NotificationSetting setting) {
        NotificationSettingJpaEntity entity = notificationSettingJpaRepository
                .findByMemberIdAndType(setting.getMemberId(), setting.getType())
                .orElseGet(() -> new NotificationSettingJpaEntity(setting.getMemberId(), setting.getType(),
                        setting.isEnabled()));
        entity.changeEnabled(setting.isEnabled());
        return notificationSettingJpaRepository.save(entity).toDomain();
    }

    @Override
    public List<Long> findDisabledMemberIds(NotificationSettingType type, List<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return List.of();
        }
        return notificationSettingJpaRepository.findDisabledMemberIds(type, memberIds);
    }
}
