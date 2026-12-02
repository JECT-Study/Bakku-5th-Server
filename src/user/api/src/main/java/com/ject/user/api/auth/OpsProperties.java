package com.ject.user.api.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 운영 전용 경로(/api/ops/**) 설정. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 *
 * @param apiKey 운영 전용 경로를 부를 때 X-Ops-Key 헤더로 보내는 공유 비밀값. 비우면 경로를 쓸 수 없다(로컬 · dev 기본)
 */
@ConfigurationProperties(prefix = "app.ops")
public record OpsProperties(String apiKey) {

    public OpsProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public boolean enabled() {
        return !apiKey.isEmpty();
    }
}
