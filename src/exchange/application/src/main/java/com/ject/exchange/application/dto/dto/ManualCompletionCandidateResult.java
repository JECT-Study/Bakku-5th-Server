package com.ject.exchange.application.dto.dto;

import java.util.List;

/**
 * 수동 완료 후보 하나. 상대 회원 정보와 요청 당시 첨부 제품 정보를 담는다 (G-02-3, AC-2)
 */
public record ManualCompletionCandidateResult(
        Long exchangeId,
        Long requesterId,
        String requesterNickname,
        List<OfferedItemResult> offeredItems
) {}
