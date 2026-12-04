package com.ject.notification.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.notification.application.contract.WishlistKeywordNotificationQuery;
import com.ject.notification.application.dto.MarketingConsentValue;
import com.ject.notification.application.dto.NotificationSettingView;
import com.ject.notification.application.port.MarketingConsentPort;
import com.ject.notification.application.port.NotificationSettingRepository;
import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 설정 &gt; 알림의 토글 조회 · 변경 (NT-5 · NT-6). 저장된 설정이 없으면 켜짐으로 본다.
 * 마케팅 정보 수신 동의는 회원 쪽(MB-7) 값을 그대로 읽고 쓴다.
 */
@Service
@Transactional(readOnly = true)
public class NotificationSettingService implements WishlistKeywordNotificationQuery {

    private final NotificationSettingRepository notificationSettingRepository;
    private final MarketingConsentPort marketingConsentPort;
    private final ServiceTime serviceTime;

    public NotificationSettingService(NotificationSettingRepository notificationSettingRepository,
                                      MarketingConsentPort marketingConsentPort, ServiceTime serviceTime) {
        this.notificationSettingRepository = notificationSettingRepository;
        this.marketingConsentPort = marketingConsentPort;
        this.serviceTime = serviceTime;
    }

    /**
     * 토글 전체를 종류 순서대로 준다. 한 번도 바꾸지 않은 토글은 켜짐 · 변경 일시 null이다.
     */
    public List<NotificationSettingView> getSettings(Long memberId) {
        Map<NotificationSettingType, NotificationSetting> saved = new EnumMap<>(NotificationSettingType.class);
        notificationSettingRepository.findAllByMemberId(memberId)
                .forEach(setting -> saved.put(setting.getType(), setting));

        List<NotificationSettingView> views = new ArrayList<>();
        for (NotificationSettingType type : NotificationSettingType.values()) {
            if (type == NotificationSettingType.MARKETING) {
                views.add(marketingView(marketingConsentPort.get(memberId)));
                continue;
            }
            NotificationSetting setting = saved.get(type);
            views.add(setting == null
                    ? new NotificationSettingView(type.name(), true, null)
                    : new NotificationSettingView(type.name(), setting.isEnabled(), setting.getChangedAt()));
        }
        return views;
    }

    /**
     * 키워드 알림 토글 상태. 위시리스트 화면(WL-1)이 칩과 함께 보여 준다.
     */
    @Override
    public boolean isEnabledFor(Long memberId) {
        return notificationSettingRepository
                .findByMemberIdAndType(memberId, NotificationSettingType.WISHLIST_KEYWORD)
                .map(NotificationSetting::isEnabled)
                .orElse(true);
    }

    /**
     * 토글 하나를 켜거나 끈다. 같은 값이면 변경 일시를 바꾸지 않는다.
     *
     * <p>마케팅을 바꿀 때 없는 회원 · 탈퇴한 회원이면 회원 쪽에서 MEMBER_201로 막는다.
     *
     * @param type 토글 종류 이름. api에서 걸러 들어오므로 알 수 없는 이름은 오지 않는다
     */
    @Transactional
    public NotificationSettingView updateSetting(Long memberId, String type, boolean enabled) {
        NotificationSettingType settingType = NotificationSettingType.valueOf(type);
        if (settingType == NotificationSettingType.MARKETING) {
            return marketingView(marketingConsentPort.change(memberId, enabled));
        }

        NotificationSetting setting = notificationSettingRepository.findByMemberIdAndType(memberId, settingType)
                .orElse(null);
        if (setting == null) {
            NotificationSetting created = notificationSettingRepository.save(
                    NotificationSetting.create(memberId, settingType, enabled));
            return new NotificationSettingView(settingType.name(), created.isEnabled(), serviceTime.now());
        }
        if (!setting.change(enabled)) {
            return new NotificationSettingView(settingType.name(), setting.isEnabled(), setting.getChangedAt());
        }
        notificationSettingRepository.save(setting);
        return new NotificationSettingView(settingType.name(), enabled, serviceTime.now());
    }

    private NotificationSettingView marketingView(MarketingConsentValue consent) {
        return new NotificationSettingView(NotificationSettingType.MARKETING.name(), consent.agreed(),
                consent.changedAt());
    }
}
