package com.ject.exchange.api.dto.response;

import com.ject.exchange.api.dto.enums.ExchangeHistoryResult;
import com.ject.exchange.application.dto.dto.ExchangeHistoryItemResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Schema(description = "교환 내역 목록 항목")
public record ExchangeHistoryItemResponse(
        @Schema(description = "교환 ID", example = "1")
        Long exchangeId,

        @Schema(description = "입장 가능한 채팅방 ID. 나갔거나 없으면 null", example = "5")
        Long chatRoomId,

        @Schema(description = "채팅방 입장 가능 여부")
        boolean chatRoomAvailable,

        @Schema(description = "내 제품명 목록", example = "[\"무선 마우스\"]")
        List<String> myItemNames,

        @Schema(description = "상대 제품명", example = "무선 키보드")
        String counterpartItemName,

        @Schema(description = "상대 회원 ID. 상대가 탈퇴해도 교환에 저장된 ID로 응답하며 null이 아니다", example = "2")
        Long counterpartMemberId,

        @Schema(description = "상대 닉네임. 탈퇴 시 \"탈퇴한 사용자\"", example = "바쿠")
        String counterpartNickname,

        @Schema(description = "결과", example = "COMPLETED")
        ExchangeHistoryResult result,

        @Schema(description = "결과 확정 시각. 완료는 교환 완료 시각, 못 함/취소는 대표 약속의 resolvedAt", example = "2026-10-26T17:00:00+09:00")
        OffsetDateTime completedAt,

        @Schema(description = "자동 완료 여부. result가 COMPLETED일 때만 true 가능")
        boolean autoCompleted
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static ExchangeHistoryItemResponse from(ExchangeHistoryItemResult result) {
        return new ExchangeHistoryItemResponse(
                result.exchangeId(),
                result.chatRoomId(),
                result.chatRoomAvailable(),
                result.myItemNames(),
                result.counterpartItemName(),
                result.counterpartMemberId(),
                result.counterpartNickname(),
                EnumMapper.map(result.result(), ExchangeHistoryResult.class),
                toSeoul(result.resolvedAt()),
                result.autoCompleted());
    }

    private static OffsetDateTime toSeoul(Instant instant) {
        return instant == null ? null : instant.atZone(SEOUL).toOffsetDateTime();
    }
}
