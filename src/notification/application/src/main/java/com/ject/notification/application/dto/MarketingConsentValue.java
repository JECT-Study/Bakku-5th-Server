package com.ject.notification.application.dto;

import java.time.Instant;

/**
 * 회원 쪽에서 읽어 온 마케팅 정보 수신 동의 (MB-7).
 *
 * @param changedAt 마지막으로 동의 · 철회한 시각, 한 번도 바꾸지 않았으면 null
 */
public record MarketingConsentValue(boolean agreed, Instant changedAt) {
}
