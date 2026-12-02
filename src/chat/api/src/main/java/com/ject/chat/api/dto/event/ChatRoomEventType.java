package com.ject.chat.api.dto.event;

/**
 * 채팅방 user destination({@code /user/queue/chat-rooms/{chatRoomId}})으로 발행하는 이벤트 종류 (#198)
 */
public enum ChatRoomEventType {

    /**
     * 메시지 저장 트랜잭션이 커밋된 뒤 양쪽 현재 참여자에게 발행하는 이벤트
     */
    MESSAGE_CREATED,

    /**
     * 기존 CARD 메시지가 terminal 상태 변화로 갱신된 뒤 양쪽 현재 참여자에게 발행하는 이벤트 (#204)
     */
    MESSAGE_UPDATED,

    /**
     * 읽음 위치가 실제로 전진했을 때 양쪽 현재 참여자에게 발행하는 이벤트 (#202)
     */
    READ_POSITION_UPDATED,

    /**
     * 이벤트 수신 회원 기준 CH-2 상태·원인이 바뀌었을 때 발행하는 이벤트 (#210)
     */
    ROOM_STATE_UPDATED,

    /**
     * 명시적 CH-7 나가기 뒤 남은 회원에게 상대 상태 변화를 알리는 이벤트 (#210)
     */
    COUNTERPART_STATUS_CHANGED
}
