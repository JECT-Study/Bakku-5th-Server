package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.port.ChatMessageImagePort;
import com.ject.chat.application.port.ChatMessageImageRejectedException;
import com.ject.image.application.contract.ImageAttachment;
import com.ject.image.application.exception.ImageKeyRejectedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * image BC의 CHAT 용도 이미지 key 확정 · 해제 계약을 호출한다
 */
@Component
@RequiredArgsConstructor
public class ChatImageAdapter implements ChatMessageImagePort {

    private static final String PURPOSE = "CHAT";

    private final ImageAttachment imageAttachment;

    @Override
    public List<String> attachToChat(Long uploaderId, Long chatRoomId, List<String> imageKeys) {
        try {
            return imageAttachment.finalizeImages(PURPOSE, uploaderId, chatRoomId, imageKeys);
        } catch (ImageKeyRejectedException e) {
            throw new ChatMessageImageRejectedException(e.getOrder(), e.getKey());
        }
    }

    @Override
    public void discardFromChat(Long chatRoomId, List<String> imageKeys) {
        imageAttachment.discardImages(PURPOSE, chatRoomId, imageKeys);
    }
}
