package com.ject.place.infrastructure.naver;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.place.naver-search")
public record NaverSearchProperties(String clientId, String clientSecret) {

    public NaverSearchProperties {
        clientId = clientId == null ? "" : clientId.trim();
        clientSecret = clientSecret == null ? "" : clientSecret.trim();
    }
}
