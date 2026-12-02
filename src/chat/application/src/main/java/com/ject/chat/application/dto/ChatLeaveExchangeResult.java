package com.ject.chat.application.dto;

import java.util.List;

/**
 * {@code ChatExchangePort#leave} 호출 결과 (CH-7)
 *
 * @param action             약속·교환 재판정 결과 종류
 * @param completedPostIds   자동 완료형 처리에서 다른 채팅방 안내가 필요한 대상·선택 첨부 게시글 ID. 그 외 action은 빈 목록
 */
public record ChatLeaveExchangeResult(ChatLeaveExchangeAction action, List<Long> completedPostIds) {

    public ChatLeaveExchangeResult {
        completedPostIds = List.copyOf(completedPostIds);
    }
}
