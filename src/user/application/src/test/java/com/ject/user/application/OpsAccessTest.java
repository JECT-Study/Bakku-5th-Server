package com.ject.user.application;

import com.ject.user.application.dto.OpsAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OpsAccessTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");

    @Test
    @DisplayName("저장 칸보다 긴 경로 · 질의 · 운영자 이름은 잘라 둔다")
    void cutsLongValues() {
        // given
        OpsAccess access = new OpsAccess("가".repeat(60), "GET", "/api/ops/" + "a".repeat(300),
                "q=" + "b".repeat(300), 200, NOW);

        // when & then
        assertEquals(50, access.actor().length());
        assertEquals(255, access.path().length());
        assertEquals(255, access.query().length());
    }

    @Test
    @DisplayName("짧은 값과 빈 질의 문자열은 그대로 둔다")
    void keepsShortValues() {
        // given
        OpsAccess access = new OpsAccess("채영", "POST", "/api/ops/members/1/ban", null, 404, NOW);

        // when & then
        assertEquals("채영", access.actor());
        assertEquals("/api/ops/members/1/ban", access.path());
        assertNull(access.query());
    }
}
