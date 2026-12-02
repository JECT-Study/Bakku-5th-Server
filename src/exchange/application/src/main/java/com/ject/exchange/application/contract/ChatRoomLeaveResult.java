package com.ject.exchange.application.contract;

import java.util.List;

/**
 * {@link ChatRoomLeaveCommand#leave} 호출 결과
 *
 * @param action           처리 결과 종류
 * @param completedPostIds 자동 완료형 처리에서 다른 채팅방 안내가 필요한 대상·선택 첨부 게시글 ID. 그 외 action은 빈 목록
 */
public record ChatRoomLeaveResult(ChatRoomLeaveAction action, List<Long> completedPostIds) {

    public ChatRoomLeaveResult {
        completedPostIds = List.copyOf(completedPostIds);
    }
}
