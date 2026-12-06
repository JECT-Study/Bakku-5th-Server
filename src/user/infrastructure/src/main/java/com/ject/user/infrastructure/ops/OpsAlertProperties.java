package com.ject.user.infrastructure.ops;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 운영자 채널 알림 설정 (PM 12/04).
 *
 * @param webhookUrl 운영자만 있는 비공개 채널의 웹훅 주소. 비우면 보내지 않고 로그만 남긴다 (로컬 · dev 기본)
 */
@ConfigurationProperties(prefix = "app.ops.alert")
public record OpsAlertProperties(String webhookUrl) {

    public OpsAlertProperties {
        webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
    }

    public boolean enabled() {
        return !webhookUrl.isEmpty();
    }
}
