package com.ject.chat.application.port;

import lombok.Getter;

/**
 * image BC가 CHAT 용도 이미지 key 확정을 거부했다. 몇 번째 key가 거부됐는지에 따라 Handler가 CHAT_013 메시지를 만든다
 */
@Getter
public class ChatMessageImageRejectedException extends RuntimeException {

    private final int order;
    private final String key;

    public ChatMessageImageRejectedException(int order, String key) {
        super(order + "번째 이미지 key를 사용할 수 없습니다. key=" + key);
        this.order = order;
        this.key = key;
    }
}
