package com.ject.chat.application.port;

import java.util.List;

/**
 * image BC에 CHAT 용도 이미지 key 확정 · 해제를 요청하는 Port
 */
public interface ChatMessageImagePort {

    /**
     * 업로더가 올린 CHAT 임시 key를 {@code chat/{chatRoomId}/...} 정식 key로 확정하고, 요청 순서를 유지해 돌려준다
     *
     * @throws ChatMessageImageRejectedException 용도 · 업로더 · 대상이 맞지 않거나 저장소에 없는 key
     */
    List<String> attachToChat(Long uploaderId, Long chatRoomId, List<String> imageKeys);

    /**
     * 이번 호출로 확정했던 정식 key를 저장소에서 지운다 (DB 저장 실패 보상). 이 방의 정식 key가 아니면 건너뛴다
     */
    void discardFromChat(Long chatRoomId, List<String> imageKeys);
}
