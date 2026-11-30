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
     * 읽음 위치가 실제로 전진했을 때 양쪽 현재 참여자에게 발행하는 이벤트 (#202)
     */
    READ_POSITION_UPDATED
}
