package com.ject.chat.application.dto;

/**
 * CH-1 채팅 목록의 요청 방향 필터. RECEIVED는 조회 회원이 게시자인 방, SENT는 요청자인 방이다
 */
public enum ChatRoomDirection {
    RECEIVED,
    SENT
}
