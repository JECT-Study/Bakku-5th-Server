package com.ject.chat.application.dto;

import java.util.List;

/**
 * 게시글별 받은 요청 채팅방 목록 결과 한 페이지
 */
public record ChatRoomPage(List<ChatRoomSummaryResult> content, ChatRoomCursor nextCursor, boolean hasNext) {
}
