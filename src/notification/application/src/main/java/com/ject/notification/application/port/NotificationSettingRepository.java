package com.ject.notification.application.port;

import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;

import java.util.List;
import java.util.Optional;

public interface NotificationSettingRepository {

    List<NotificationSetting> findAllByMemberId(Long memberId);

    Optional<NotificationSetting> findByMemberIdAndType(Long memberId, NotificationSettingType type);

    NotificationSetting save(NotificationSetting setting);

    /**
     * 그 종류를 끈 회원만 골라 준다. 푸시를 보낼 때 받는 사람이 여러 명이라 한 번에 확인한다.
     */
    List<Long> findDisabledMemberIds(NotificationSettingType type, List<Long> memberIds);
}
