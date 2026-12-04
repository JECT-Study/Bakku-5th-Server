package com.ject.post.infrastructure.adapter;

import com.ject.chat.application.dto.PostChatRequestCount;
import com.ject.chat.application.dto.PostChatRoomInfo;
import com.ject.chat.application.query.PostChatRequestCountQuery;
import com.ject.chat.application.query.PostChatRoomQuery;
import com.ject.post.application.port.PostChatPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PostChatAdapter implements PostChatPort {

    private final PostChatRoomQuery postChatRoomQuery;
    private final PostChatRequestCountQuery postChatRequestCountQuery;

    @Override
    public ChatRoomInfo chatRoomInfo(Long viewerId, Long postId) {
        PostChatRoomInfo info = postChatRoomQuery.getPostChatRoomInfo(viewerId, postId);
        return new ChatRoomInfo(info.chatRoomId(), info.hasLeftChatRoom(), info.requestCount());
    }

    @Override
    public Map<Long, Integer> requestCounts(List<Long> postIds) {
        if (postIds.isEmpty()) {
            return Map.of();
        }
        return postChatRequestCountQuery.getRequestCounts(postIds).stream()
                .collect(Collectors.toMap(PostChatRequestCount::postId, PostChatRequestCount::requestCount));
    }
}
