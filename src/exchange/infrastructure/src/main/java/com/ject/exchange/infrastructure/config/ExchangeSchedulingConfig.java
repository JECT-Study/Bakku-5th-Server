package com.ject.exchange.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 자동 완료 1분 배치를 켠다 (F-03-1, #249)
 */
@Configuration
@EnableScheduling
public class ExchangeSchedulingConfig {
}
