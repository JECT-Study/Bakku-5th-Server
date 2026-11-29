package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.dto.ChatRoomListPage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.common.core.cqrs.query.Query;
import lombok.Builder;

/**
 * CH-1 전체 채팅 목록 조회. status·direction 생략은 전체이며, cursor 생략은 첫 페이지다
 *
 * @param viewerId  조회 회원 ID
 * @param status    게시글 상태 필터. null이면 전체
 * @param direction 요청 방향 필터. null이면 전체
 * @param cursor    이전 페이지의 마지막 커서. null이면 첫 페이지
 * @param size      한 페이지 크기 (1~50)
 */
public record GetChatRoomsQuery(
        Long viewerId,
        ChatRoomListStatus status,
        ChatRoomDirection direction,
        ChatRoomCursor cursor,
        Integer size
) implements Query<ChatRoomListPage> {

    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 50;

    // API가 이미 거르는 입력(enum 변환, size 범위)도 application 경계에서 다시 방어한다.
    // ChatRoomCursor 자체가 두 값의 동시 존재를 보장하므로 cursor는 null이거나 완전한 값이다
    @Builder
    public GetChatRoomsQuery {
        if (viewerId == null) {
            throw new IllegalArgumentException("조회 회원 ID가 필요합니다.");
        }
        if (size == null || size < MIN_SIZE || size > MAX_SIZE) {
            throw new IllegalArgumentException("size는 " + MIN_SIZE + "~" + MAX_SIZE + " 사이여야 합니다.");
        }
    }
}
