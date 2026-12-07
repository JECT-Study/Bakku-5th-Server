package com.ject.place.api.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlaceSwaggerConfig {

    @Bean
    public GroupedOpenApi placeGroupedOpenApi() {
        return GroupedOpenApi.builder()
                .group("place")
                .packagesToScan("com.ject.place.api")
                .addOpenApiCustomizer(openApi -> openApi.getInfo()
                        .title("Bakku-5th-Server API - place")
                        .description("Bakku 서비스 API 명세"))
                .build();
    }
}
