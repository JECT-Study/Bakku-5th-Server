package com.ject.exchange.api.dto.response;

import com.ject.exchange.api.dto.enums.ConfirmationAnswer;
import com.ject.exchange.api.dto.enums.ConfirmationResult;
import com.ject.exchange.api.dto.enums.NotMetReason;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

@Schema(description = "교환 확인 정보")
public record ConfirmationResponse(
        @Schema(description = "교환 확인이 열리는 시각 (약속 시각 + 30분, 지금 바로는 확정 시각 + 30분). 열리기 전이면 null", example = "2026-10-27T15:30:00+09:00")
        OffsetDateTime askedAt,

        @Schema(description = "교환 확인 결과. 결과 전이면 null")
        ConfirmationResult result,

        @Schema(description = "3일 무응답 자동 완료 여부", example = "false")
        boolean autoCompleted,

        @Schema(description = "내 응답. 응답 전이면 null")
        ConfirmationAnswer myAnswer,

        @Schema(description = "결과 확정 시각. 결과 전이면 null")
        OffsetDateTime resolvedAt,

        @Schema(description = "상대방의 교환 실패 사유. 상대방이 NOT_MET으로 응답하지 않았으면 null", example = "MUTUAL_CANCEL")
        NotMetReason partnerNotMetReason,

        @Schema(description = "상대방이 교환 실패 사유를 제출할 수 있는 마감 시각. 교환 확인 전이면 null", example = "2026-10-30T15:30:00+09:00")
        OffsetDateTime reasonDeadlineAt
) {
}
