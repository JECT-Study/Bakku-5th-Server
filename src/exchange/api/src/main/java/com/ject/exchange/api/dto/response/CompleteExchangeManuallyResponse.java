package com.ject.exchange.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "교환 완료로 바꾸기 결과")
public record CompleteExchangeManuallyResponse(
        @Schema(description = "완료한 교환 ID", example = "15")
        Long exchangeId
) {
    public static CompleteExchangeManuallyResponse from(Long exchangeId) {
        return new CompleteExchangeManuallyResponse(exchangeId);
    }
}
