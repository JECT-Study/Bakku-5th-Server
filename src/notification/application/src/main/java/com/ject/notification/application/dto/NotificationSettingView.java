package com.ject.notification.application.dto;

import java.time.Instant;

/**
 * 알림 설정 토글 하나 (NT-5).
 *
 * @param type      토글 종류 이름 (EXCHANGE_REQUEST · CHAT · APPOINTMENT · WISHLIST_KEYWORD · NOW_EXCHANGE_REPEAT · MARKETING)
 * @param changedAt 마지막 변경 일시, 한 번도 바꾸지 않았으면 null
 */
public record NotificationSettingView(String type, boolean enabled, Instant changedAt) {
}
