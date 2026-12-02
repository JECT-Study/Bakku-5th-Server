package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomPage;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * 게시글별 받은 요청 채팅방 목록 조회. 조회 회원({@code viewerId})이 게시글 작성자가 아니면 CHAT_015, 게시글이
 * 없으면 CHAT_014
 *
 * @param viewerId 조회 회원 ID
 * @param postId   대상 게시글 ID
 * @param cursor   이전 페이지의 마지막 커서. null이면 첫 페이지
 * @param size     한 페이지 크기 (1~50)
 */
public record GetPostChatRoomsQuery(
        Long viewerId,
        Long postId,
        ChatRoomCursor cursor,
        Integer size
) implements Query<ChatRoomPage> {

    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 50;

    @Builder
    public GetPostChatRoomsQuery {
        if (viewerId == null || postId == null) {
            throw new IllegalArgumentException("조회 회원 ID와 게시글 ID가 필요합니다.");
        }
        if (size == null || size < MIN_SIZE || size > MAX_SIZE) {
            throw new IllegalArgumentException("size는 " + MIN_SIZE + "~" + MAX_SIZE + " 사이여야 합니다.");
        }
    }
}
