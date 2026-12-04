package com.ject.exchange.api.dto.response;

import com.ject.common.web.image.ImageUrlResolver;
import com.ject.exchange.application.dto.dto.ManualCompletionCandidateResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "교환 완료로 바꾸기 후보")
public record ManualCompletionCandidateResponse(
        @Schema(description = "교환 ID", example = "15")
        Long exchangeId,

        @Schema(description = "상대 회원 ID", example = "42")
        Long requesterId,

        @Schema(description = "상대 닉네임", example = "치이카와러버")
        String requesterNickname,

        @Schema(description = "요청 당시 첨부 제품 목록")
        List<OfferedItemResponse> offeredItems
) {
    public static ManualCompletionCandidateResponse from(ManualCompletionCandidateResult result,
                                                          ImageUrlResolver imageUrlResolver) {
        return new ManualCompletionCandidateResponse(
                result.exchangeId(),
                result.requesterId(),
                result.requesterNickname(),
                result.offeredItems().stream()
                        .map(item -> OfferedItemResponse.from(item, imageUrlResolver))
                        .toList());
    }
}
