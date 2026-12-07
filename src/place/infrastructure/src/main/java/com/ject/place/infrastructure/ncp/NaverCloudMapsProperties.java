package com.ject.place.infrastructure.ncp;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.place.naver-cloud-maps")
public record NaverCloudMapsProperties(String clientId, String clientSecret) {

    public NaverCloudMapsProperties {
        clientId = clientId == null ? "" : clientId.trim();
        clientSecret = clientSecret == null ? "" : clientSecret.trim();
    }
}
