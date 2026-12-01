package com.ject.chat.application.service;

import com.ject.chat.application.dto.query.GetChatTotalUnreadCountQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 회원 기준 차단 관계를 제외한 전체 안 읽은 수를 CH-1과 같은 규칙으로 조회한다 (#210)
 */
@Service
@RequiredArgsConstructor
public class GetChatTotalUnreadCountHandler implements QueryHandler<GetChatTotalUnreadCountQuery, Integer> {

    private final ChatRoomListReader chatRoomListReader;
    private final ChatMemberPort chatMemberPort;

    @Override
    @Transactional(readOnly = true)
    public Integer handle(GetChatTotalUnreadCountQuery query) {
        List<Long> excludedCounterpartIds = chatMemberPort.getBlockRelatedMemberIds(query.viewerMemberId());
        return chatRoomListReader.sumUnreadCount(query.viewerMemberId(), excludedCounterpartIds);
    }
}
