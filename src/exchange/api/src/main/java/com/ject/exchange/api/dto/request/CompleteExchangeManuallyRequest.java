package com.ject.exchange.api.dto.request;

import com.ject.exchange.application.dto.command.CompleteExchangeManuallyCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "교환 완료로 바꾸기 요청")
public record CompleteExchangeManuallyRequest(
        @Schema(description = "완료할 교환 ID", example = "15")
        @NotNull
        Long exchangeId
) {
    public CompleteExchangeManuallyCommand toCommand(Long postId, Long ownerId) {
        return new CompleteExchangeManuallyCommand(postId, exchangeId, ownerId);
    }
}
