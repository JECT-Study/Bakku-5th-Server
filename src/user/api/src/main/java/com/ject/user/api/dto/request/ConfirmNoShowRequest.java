package com.ject.user.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 운영 전용 노쇼 인정 요청.
 *
 * @param appointmentId 못 만난 이유가 남은 약속 id (교환 BC)
 * @param memo          운영자가 남기는 판단 근거, 선택
 */
public record ConfirmNoShowRequest(

        @Schema(description = "약속 ID", example = "412")
        @NotNull
        Long appointmentId,

        @Schema(description = "운영자 메모 (최대 300자)", example = "채팅 기록에서 상대가 나오지 않은 것을 확인")
        @Size(max = 300)
        String memo) {
}
