package com.ject.chat.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * 회원 기준 차단·퇴장 방을 제외한 전체 안 읽은 수를 조회한다. CH-7 나가기 뒤
 * {@code ROOM_REMOVED} 발행 시 최신 총합을 계산하는 데 쓴다 (#210)
 *
 * @param viewerMemberId 전체 안 읽은 수를 받을 회원
 */
public record GetChatTotalUnreadCountQuery(
        Long viewerMemberId
) implements Query<Integer> {
    @Builder
    public GetChatTotalUnreadCountQuery {
    }
}
