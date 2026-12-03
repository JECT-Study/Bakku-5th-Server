package com.ject.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IntegrationContextIntegrationTest extends IntegrationTestSupport {

    @Test
    @DisplayName("전체 애플리케이션 컨텍스트는 테스트 전용 PostgreSQL과 Redis로 기동한다")
    void contextLoads() {
    }
}
