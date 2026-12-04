package com.ject.post.infrastructure.adapter;

import com.ject.chat.application.dto.PostChatRequestCount;
import com.ject.chat.application.dto.PostChatRoomInfo;
import com.ject.chat.application.query.PostChatRequestCountQuery;
import com.ject.chat.application.query.PostChatRoomQuery;
import com.ject.post.application.port.PostChatPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PostChatAdapterTest {

    private final FakePostChatRoomQuery chatRoomQuery = new FakePostChatRoomQuery();
    private final FakePostChatRequestCountQuery requestCountQuery = new FakePostChatRequestCountQuery();
    private final PostChatAdapter adapter = new PostChatAdapter(chatRoomQuery, requestCountQuery);

    @Test
    @DisplayName("보는 사람 · 게시글로 채팅 도메인을 조회해 내 채팅방 · 나간 이력 · 요청 수를 그대로 받는다")
    void chatRoomInfo() {
        PostChatPort.ChatRoomInfo info = adapter.chatRoomInfo(3L, 10L);

        assertEquals(new PostChatPort.ChatRoomInfo(55L, false, 2), info);
        assertEquals(3L, chatRoomQuery.receivedUserId);
        assertEquals(10L, chatRoomQuery.receivedPostId);
    }

    @Test
    @DisplayName("여러 게시글의 요청 수를 채팅 도메인에 한 번에 물어 글 id별로 받는다")
    void requestCounts() {
        Map<Long, Integer> counts = adapter.requestCounts(List.of(30L, 29L));

        assertEquals(Map.of(30L, 3, 29L, 0), counts);
        assertEquals(List.of(30L, 29L), requestCountQuery.receivedPostIds);
        assertEquals(1, requestCountQuery.calls);
    }

    @Test
    @DisplayName("빈 목록이면 채팅 도메인을 부르지 않는다")
    void requestCounts_empty() {
        assertEquals(Map.of(), adapter.requestCounts(List.of()));
        assertEquals(0, requestCountQuery.calls);
    }

    private static class FakePostChatRequestCountQuery implements PostChatRequestCountQuery {

        private List<Long> receivedPostIds;
        private int calls;

        @Override
        public List<PostChatRequestCount> getRequestCounts(Collection<Long> postIds) {
            this.calls++;
            this.receivedPostIds = List.copyOf(postIds);
            return postIds.stream().map(id -> new PostChatRequestCount(id, id == 30L ? 3 : 0)).toList();
        }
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
