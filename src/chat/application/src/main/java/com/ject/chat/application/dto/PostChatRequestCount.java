package com.ject.chat.application.dto;

/**
 * 게시글 하나의 활성 채팅 요청 수를 담은 불변 반환 모델 (#253).
 *
 * @param postId       게시글 ID
 * @param requestCount 이 게시글로 열린 방 중 요청자가 나가지 않은 방 수. 0 이상이다
 */
public record PostChatRequestCount(Long postId, int requestCount) {

    /**
     * 음수 요청 수를 거부한다.
     *
     * @throws IllegalArgumentException {@code requestCount}가 음수일 때
     */
    public PostChatRequestCount {
        if (requestCount < 0) {
            throw new IllegalArgumentException("요청 수는 음수일 수 없습니다.");
        }
    }
}
