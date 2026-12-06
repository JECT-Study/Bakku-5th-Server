package com.ject.user.api.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpsPropertiesTest {

    @Test
    @DisplayName("운영자별 키를 이름과 함께 읽는다")
    void actorsByKey() {
        // given
        OpsProperties properties = new OpsProperties(null, " 채영:key-1, 수민 : key-2 ");

        // when & then
        assertEquals(Map.of("key-1", "채영", "key-2", "수민"), properties.actorsByKey());
        assertTrue(properties.enabled());
        assertFalse(properties.sharedKeyOnly());
    }

    @Test
    @DisplayName("공용 키는 '공용' 이름으로 함께 쓴다")
    void actorsByKey_withSharedKey() {
        // given
        OpsProperties properties = new OpsProperties("shared-key", "채영:key-1");

        // when & then
        assertEquals(Map.of("key-1", "채영", "shared-key", OpsProperties.SHARED_ACTOR), properties.actorsByKey());
        assertFalse(properties.sharedKeyOnly());
    }

    @Test
    @DisplayName("공용 키만 있으면 운영자를 식별할 수 없다")
    void sharedKeyOnly() {
        // given
        OpsProperties properties = new OpsProperties("shared-key", null);

        // when & then
        assertEquals(Map.of("shared-key", OpsProperties.SHARED_ACTOR), properties.actorsByKey());
        assertTrue(properties.sharedKeyOnly());
    }

    @Test
    @DisplayName("이름이나 키가 빠진 항목은 버리고, 아무 키도 없으면 경로를 쓸 수 없다")
    void invalidEntries() {
        // given
        OpsProperties properties = new OpsProperties(null, "채영,:key-2,수민:, ,미나:key-5");

        // when & then
        assertEquals(Map.of("key-5", "미나"), properties.actorsByKey());
        assertTrue(new OpsProperties(null, null).actorsByKey().isEmpty());
        assertFalse(new OpsProperties(null, null).enabled());
    }
}
