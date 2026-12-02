package com.ject.post.infrastructure.adapter;

import com.ject.chat.application.dto.PostChatRoomInfo;
import com.ject.chat.application.query.PostChatRoomQuery;
import com.ject.post.application.port.PostChatPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PostChatAdapterTest {

    @Test
    @DisplayName("보는 사람 · 게시글로 채팅 도메인을 조회해 내 채팅방 · 나간 이력 · 요청 수를 그대로 받는다")
    void chatRoomInfo() {
        FakePostChatRoomQuery chatRoomQuery = new FakePostChatRoomQuery();
        PostChatAdapter adapter = new PostChatAdapter(chatRoomQuery);

        PostChatPort.ChatRoomInfo info = adapter.chatRoomInfo(3L, 10L);

        assertEquals(new PostChatPort.ChatRoomInfo(55L, false, 2), info);
        assertEquals(3L, chatRoomQuery.receivedUserId);
        assertEquals(10L, chatRoomQuery.receivedPostId);
    }

    private static class FakePostChatRoomQuery implements PostChatRoomQuery {

        private Long receivedUserId;
        private Long receivedPostId;

        @Override
        public PostChatRoomInfo getPostChatRoomInfo(Long userId, Long postId) {
            this.receivedUserId = userId;
            this.receivedPostId = postId;
            return new PostChatRoomInfo(55L, false, 2);
        }
    }
}
