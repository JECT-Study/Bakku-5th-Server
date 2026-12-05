package com.ject.exchange.api.dto.response;

import com.ject.exchange.application.dto.dto.ExchangeHistoryPageResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "교환 내역 목록 페이지")
public record ExchangeHistoryPageResponse(
        @Schema(description = "이 페이지의 항목")
        List<ExchangeHistoryItemResponse> items,

        @Schema(description = "다음 페이지 cursor. 없으면 null")
        String nextCursor,

        @Schema(description = "다음 페이지 존재 여부")
        boolean hasNext
) {
    public static ExchangeHistoryPageResponse from(ExchangeHistoryPageResult result) {
        return new ExchangeHistoryPageResponse(
                result.items().stream().map(ExchangeHistoryItemResponse::from).toList(),
                result.nextCursor(),
                result.hasNext());
    }
}
