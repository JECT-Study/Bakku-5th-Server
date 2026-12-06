package com.ject.exchange.application.dto.dto;

import java.time.Instant;
import java.util.List;

/**
 * 교환 내역 목록 한 항목 (G-04-1, AC-5)
 *
 * @param exchangeId          교환 ID
 * @param chatRoomId          입장 가능한 채팅방 ID. 나갔거나 없으면 null
 * @param chatRoomAvailable   채팅방 입장 가능 여부
 * @param myItemNames         내 제품명 목록
 * @param counterpartItemName 상대 제품명
 * @param counterpartMemberId 상대 회원 ID
 * @param counterpartNickname 상대 닉네임. 탈퇴 시 "탈퇴한 사용자"
 * @param result              결과 분류
 * @param resolvedAt          결과 확정 시각
 * @param autoCompleted       자동 완료 여부. result가 COMPLETED가 아니면 항상 false
 */
public record ExchangeHistoryItemResult(
        Long exchangeId,
        Long chatRoomId,
        boolean chatRoomAvailable,
        List<String> myItemNames,
        String counterpartItemName,
        Long counterpartMemberId,
        String counterpartNickname,
        ExchangeHistoryResult result,
        Instant resolvedAt,
        boolean autoCompleted
) {}
