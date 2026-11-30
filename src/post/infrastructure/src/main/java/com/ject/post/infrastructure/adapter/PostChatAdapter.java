package com.ject.post.infrastructure.adapter;

import com.ject.chat.application.dto.PostChatRoomInfo;
import com.ject.chat.application.query.PostChatRoomQuery;
import com.ject.post.application.port.PostChatPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PostChatAdapter implements PostChatPort {

    private final PostChatRoomQuery postChatRoomQuery;

    @Override
    public ChatRoomInfo chatRoomInfo(Long viewerId, Long postId) {
        PostChatRoomInfo info = postChatRoomQuery.getPostChatRoomInfo(viewerId, postId);
        return new ChatRoomInfo(info.chatRoomId(), info.hasLeftChatRoom(), info.requestCount());
    }
}
