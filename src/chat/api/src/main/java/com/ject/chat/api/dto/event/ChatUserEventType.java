package com.ject.chat.api.dto.event;

/**
 * 회원 전역 user destination({@code /user/queue/chat-rooms})으로 발행하는 이벤트 종류 (#202)
 */
public enum ChatUserEventType {

    /**
     * 읽음 위치가 실제로 전진했을 때 읽은 회원에게 발행하는, 해당 방의 CH-1 목록 행 전체 스냅샷 이벤트
     */
    ROOM_SUMMARY_UPDATED,

    /**
     * 읽음 위치가 실제로 전진했을 때 읽은 회원에게 발행하는 전체 안 읽은 수 이벤트
     */
    TOTAL_UNREAD_COUNT_UPDATED
}
