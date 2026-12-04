package com.ject.post.application.port;

import java.util.List;
import java.util.Map;

public interface PostChatPort {

    ChatRoomInfo chatRoomInfo(Long viewerId, Long postId);

    // 글 id → 상대가 나가지 않은 채팅방 수, 요청이 없는 글은 0
    Map<Long, Integer> requestCounts(List<Long> postIds);

    record ChatRoomInfo(Long chatRoomId, boolean hasLeftChatRoom, int requestCount) {
    }
}
