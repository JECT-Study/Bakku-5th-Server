package com.ject.exchange.api.dto.response;

import com.ject.exchange.api.dto.enums.ExchangeHistoryResult;
import com.ject.exchange.application.dto.dto.ExchangeHistoryItemResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExchangeHistoryItemResponseTest {

    @Test
    @DisplayName("교환 내역 응답은 상대 회원 ID만 추가하고 제품 이미지와 제품 ID는 노출하지 않는다")
    void components_addCounterpartMemberIdWithoutProductImageOrProductId() {
        List<String> componentNames = Arrays.stream(ExchangeHistoryItemResponse.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();

        assertEquals(List.of("exchangeId", "chatRoomId", "chatRoomAvailable", "myItemNames",
                "counterpartItemName", "counterpartMemberId", "counterpartNickname", "result", "completedAt",
                "autoCompleted"), componentNames);
    }

    @Test
    @DisplayName("교환 내역 결과의 상대 회원 ID를 camelCase 응답 필드로 변환한다")
    void from_mapsCounterpartMemberId() {
        ExchangeHistoryItemResponse response = ExchangeHistoryItemResponse.from(new ExchangeHistoryItemResult(
                1L, 2L, true, List.of("내 제품"), "상대 제품", 200L, "상대방",
                com.ject.exchange.application.dto.dto.ExchangeHistoryResult.COMPLETED,
                Instant.parse("2026-12-05T01:00:00Z"), false));

        assertEquals(200L, response.counterpartMemberId());
        assertEquals(ExchangeHistoryResult.COMPLETED, response.result());
    }
}
