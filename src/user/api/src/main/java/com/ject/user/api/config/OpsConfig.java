package com.ject.user.api.config;

import com.ject.user.api.auth.OpsAuthenticationFilter;
import com.ject.user.api.auth.OpsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 운영 전용 경로(/api/ops/**) 설정. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 * 컨트롤러는 항상 올라오므로 필터도 항상 등록하고, 키(app.ops.api-key)가 없으면 필터가 모두 404로 막는다.
 */
@Configuration
@EnableConfigurationProperties(OpsProperties.class)
public class OpsConfig {

    private static final Logger log = LoggerFactory.getLogger(OpsConfig.class);

    @Bean
    public FilterRegistrationBean<OpsAuthenticationFilter> opsAuthenticationFilter(OpsProperties opsProperties) {
        if (opsProperties.enabled()) {
            log.info("운영 전용 경로(/api/ops/**)를 켰습니다. 관리자 페이지가 생기면 지웁니다.");
        } else {
            log.info("운영 전용 경로(/api/ops/**) 키가 없어 모두 404로 막습니다.");
        }
        FilterRegistrationBean<OpsAuthenticationFilter> registration = new FilterRegistrationBean<>(
                new OpsAuthenticationFilter(opsProperties.apiKey()));
        registration.addUrlPatterns("/api/ops/*");
        return registration;
    }
}
