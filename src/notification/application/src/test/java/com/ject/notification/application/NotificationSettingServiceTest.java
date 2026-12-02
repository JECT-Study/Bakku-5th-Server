package com.ject.notification.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.notification.application.dto.MarketingConsentValue;
import com.ject.notification.application.dto.NotificationSettingView;
import com.ject.notification.application.port.MarketingConsentPort;
import com.ject.notification.application.service.NotificationSettingService;
import com.ject.notification.domain.domain.NotificationSettingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationSettingServiceTest {

    private static final Long MEMBER_ID = 101L;
    private static final Instant NOW = Instant.parse("2026-12-02T13:00:00Z");
    private static final Instant CHANGED_AT = Instant.parse("2026-12-01T05:00:00Z");

    private FakeNotificationSettingRepository settingRepository;
    private FakeMarketingConsentPort marketingConsentPort;
    private NotificationSettingService settingService;

    @BeforeEach
    void setUp() {
        settingRepository = new FakeNotificationSettingRepository();
        settingRepository.changedAt(CHANGED_AT);
        marketingConsentPort = new FakeMarketingConsentPort();
        settingService = new NotificationSettingService(settingRepository, marketingConsentPort,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
    }

    @Test
    @DisplayName("한 번도 바꾸지 않은 토글은 켜짐 · 변경 일시 null로 준다")
    void getSettingsDefaultsToEnabled() {
        // when
        List<NotificationSettingView> settings = settingService.getSettings(MEMBER_ID);

        // then
        assertEquals(NotificationSettingType.values().length, settings.size());
        NotificationSettingView chat = find(settings, NotificationSettingType.CHAT);
        assertTrue(chat.enabled());
        assertNull(chat.changedAt());
    }

    @Test
    @DisplayName("저장된 토글은 저장된 값 · 변경 일시로 준다")
    void getSettingsReturnsSavedValue() {
        // given
        settingRepository.save(MEMBER_ID, NotificationSettingType.APPOINTMENT, false);

        // when
        NotificationSettingView appointment = find(settingService.getSettings(MEMBER_ID),
                NotificationSettingType.APPOINTMENT);

        // then
        assertFalse(appointment.enabled());
        assertEquals(CHANGED_AT, appointment.changedAt());
    }

    @Test
    @DisplayName("마케팅은 알림 설정이 아니라 회원 쪽 값을 읽는다")
    void getSettingsReadsMarketingFromMember() {
        // given
        marketingConsentPort.set(false, CHANGED_AT);

        // when
        NotificationSettingView marketing = find(settingService.getSettings(MEMBER_ID),
                NotificationSettingType.MARKETING);

        // then
        assertFalse(marketing.enabled());
        assertEquals(CHANGED_AT, marketing.changedAt());
        assertTrue(settingRepository.findAllByMemberId(MEMBER_ID).isEmpty());
    }

    @Test
    @DisplayName("토글을 끄면 저장되고 다시 조회해도 꺼진 상태가 유지된다")
    void updateSettingSaves() {
        // when
        NotificationSettingView changed = settingService.updateSetting(MEMBER_ID, "CHAT", false);

        // then
        assertFalse(changed.enabled());
        assertEquals(NOW, changed.changedAt());
        assertFalse(find(settingService.getSettings(MEMBER_ID), NotificationSettingType.CHAT).enabled());
    }

    @Test
    @DisplayName("같은 값으로 다시 바꾸면 변경 일시를 바꾸지 않는다")
    void updateSettingWithSameValueKeepsChangedAt() {
        // given
        settingRepository.save(MEMBER_ID, NotificationSettingType.CHAT, false);

        // when
        NotificationSettingView changed = settingService.updateSetting(MEMBER_ID, "CHAT", false);

        // then
        assertFalse(changed.enabled());
        assertEquals(CHANGED_AT, changed.changedAt());
    }

    @Test
    @DisplayName("마케팅을 바꾸면 회원 쪽 값을 바꾸고 알림 설정에는 저장하지 않는다")
    void updateMarketingGoesToMember() {
        // when
        NotificationSettingView changed = settingService.updateSetting(MEMBER_ID, "MARKETING", false);

        // then
        assertFalse(changed.enabled());
        assertEquals(List.of("change:101:false"), marketingConsentPort.calls);
        assertTrue(settingRepository.findAllByMemberId(MEMBER_ID).isEmpty());
    }

    private static NotificationSettingView find(List<NotificationSettingView> settings,
                                                NotificationSettingType type) {
        return settings.stream()
                .filter(setting -> setting.type().equals(type.name()))
                .findFirst()
                .orElseThrow();
    }

    private static class FakeMarketingConsentPort implements MarketingConsentPort {

        private final List<String> calls = new ArrayList<>();
        private MarketingConsentValue value = new MarketingConsentValue(true, null);

        void set(boolean agreed, Instant changedAt) {
            this.value = new MarketingConsentValue(agreed, changedAt);
        }

        @Override
        public MarketingConsentValue get(Long memberId) {
            calls.add("get:" + memberId);
            return value;
        }

        @Override
        public MarketingConsentValue change(Long memberId, boolean agreed) {
            calls.add("change:" + memberId + ":" + agreed);
            value = new MarketingConsentValue(agreed, NOW);
            return value;
        }
    }
}
