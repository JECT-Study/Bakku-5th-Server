package com.ject.post.application;

import com.ject.post.application.port.PostChatPort;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FakePostChatPort implements PostChatPort {

    private static final ChatRoomInfo NONE = new ChatRoomInfo(null, false, 0);

    private final Map<String, ChatRoomInfo> infos = new HashMap<>();
    private final Map<Long, Integer> requestCounts = new HashMap<>();
    public final List<List<Long>> requestCountCalls = new ArrayList<>();

    public FakePostChatPort given(Long viewerId, Long postId, ChatRoomInfo info) {
        infos.put(viewerId + ":" + postId, info);
        return this;
    }

    public FakePostChatPort givenRequestCount(Long postId, int count) {
        requestCounts.put(postId, count);
        return this;
    }

    @Override
    public ChatRoomInfo chatRoomInfo(Long viewerId, Long postId) {
        return infos.getOrDefault(viewerId + ":" + postId, NONE);
    }

    @Override
    public Map<Long, Integer> requestCounts(List<Long> postIds) {
        requestCountCalls.add(List.copyOf(postIds));
        Map<Long, Integer> counts = new LinkedHashMap<>();
        postIds.forEach(id -> counts.put(id, requestCounts.getOrDefault(id, 0)));
        return counts;
    }
}
