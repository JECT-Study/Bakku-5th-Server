package com.ject.post.application;

import com.ject.post.application.port.PostChatPort;

import java.util.HashMap;
import java.util.Map;

public class FakePostChatPort implements PostChatPort {

    private static final ChatRoomInfo NONE = new ChatRoomInfo(null, false, 0);

    private final Map<String, ChatRoomInfo> infos = new HashMap<>();

    public FakePostChatPort given(Long viewerId, Long postId, ChatRoomInfo info) {
        infos.put(viewerId + ":" + postId, info);
        return this;
    }

    @Override
    public ChatRoomInfo chatRoomInfo(Long viewerId, Long postId) {
        return infos.getOrDefault(viewerId + ":" + postId, NONE);
    }
}
