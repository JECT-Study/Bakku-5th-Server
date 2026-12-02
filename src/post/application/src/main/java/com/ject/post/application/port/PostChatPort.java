package com.ject.post.application.port;

public interface PostChatPort {

    ChatRoomInfo chatRoomInfo(Long viewerId, Long postId);

    record ChatRoomInfo(Long chatRoomId, boolean hasLeftChatRoom, int requestCount) {
    }
}
