package com.ject.user.application.dto;

import java.time.Instant;

/**
 * 마케팅 정보 수신 동의 (MB-7). 다른 BC에도 주는 값이라 도메인 객체를 담지 않는다.
 *
 * @param changedAt 마지막으로 동의 · 철회한 시각
 */
public record MarketingConsent(boolean agreed, Instant changedAt) {
}
