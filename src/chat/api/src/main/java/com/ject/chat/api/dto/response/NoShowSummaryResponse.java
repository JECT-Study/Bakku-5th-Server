package com.ject.chat.api.dto.response;

import com.ject.chat.application.dto.ChatNoShowSummary;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "로그인 회원 본인의 노쇼 요약")
public record NoShowSummaryResponse(
        @Schema(description = "인정된 노쇼 수. 기록이 없으면 0", example = "1")
        int confirmedCount,

        @Schema(description = "확인 중인 노쇼 수. 기록이 없으면 0", example = "0")
        int pendingCount
) {

    public static NoShowSummaryResponse from(ChatNoShowSummary noShow) {
        return new NoShowSummaryResponse(noShow.confirmedCount(), noShow.pendingCount());
    }
}
