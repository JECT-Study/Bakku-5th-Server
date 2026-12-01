package com.ject.user.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/**
 * 운영 전용 기간 이용 제한 요청.
 *
 * @param until 제한이 풀리는 시각 (7일 · 30일), 지금보다 뒤여야 한다
 */
public record RestrictMemberRequest(

        @Schema(description = "이용 제한이 풀리는 시각", example = "2026-12-09T00:00:00+09:00")
        @NotNull
        @Future
        OffsetDateTime until) {
}
