package com.ject.notification.domain;

import com.ject.common.event.notification.NotificationType;
import com.ject.notification.domain.domain.NotificationSetting;
import com.ject.notification.domain.domain.NotificationSettingType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationSettingTest {

    @Test
    @DisplayName("값이 바뀌면 true를 주고 바뀐 값을 담는다")
    void change() {
        // given
        NotificationSetting setting = NotificationSetting.create(101L, NotificationSettingType.CHAT, true);

        // when
        boolean changed = setting.change(false);

        // then
        assertTrue(changed);
        assertFalse(setting.isEnabled());
    }

    @Test
    @DisplayName("같은 값이면 false를 줘서 변경 일시를 바꾸지 않게 한다")
    void changeWithSameValue() {
        // given
        NotificationSetting setting = NotificationSetting.create(101L, NotificationSettingType.CHAT, true);

        // when
        boolean changed = setting.change(true);

        // then
        assertFalse(changed);
        assertTrue(setting.isEnabled());
    }

    @Test
    @DisplayName("마케팅은 회원 쪽 값이라 알림 설정으로 만들 수 없다")
    void createMarketing() {
        assertThrows(IllegalArgumentException.class,
                () -> NotificationSetting.create(101L, NotificationSettingType.MARKETING, true));
    }

    @Test
    @DisplayName("약속 알림은 모두 약속 토글 하나로 끈다")
    void appointmentTypesShareOneToggle() {
        assertEquals(NotificationSettingType.APPOINTMENT,
                NotificationSettingType.of(NotificationType.APPOINTMENT_PROPOSED));
        assertEquals(NotificationSettingType.APPOINTMENT,
                NotificationSettingType.of(NotificationType.APPOINTMENT_CANCELED));
        assertEquals(NotificationSettingType.APPOINTMENT,
                NotificationSettingType.of(NotificationType.APPOINTMENT_REMINDER));
    }

    @Test
    @DisplayName("운영 안내 · 정보 변동은 토글이 없어 설정으로 끌 수 없다")
    void typesWithoutToggle() {
        assertNull(NotificationSettingType.of(NotificationType.OPERATION_NOTICE));
        assertNull(NotificationSettingType.of(NotificationType.POST_DELETED));
        assertNull(NotificationSettingType.of(NotificationType.AUTO_COMPLETED));
    }
}
