package com.ject.chat.application.contract;

/**
 * 다른 BC(예: image)가 채팅방의 현재 참여자 여부를 조회하는 application 공개 계약. image 도메인이 채팅 이미지 키
 * `chat/{chatRoomId}/...`의 조회 권한을 판단할 때 이 계약으로 호출자의 참여 상태를 확인한다. 조회 전용이며 예외를
 * 호출 도메인에 노출하지 않는다 (#302)
 */
public interface ChatRoomParticipantLookup {

    /**
     * 지정한 회원이 지정한 채팅방에 현재 참여 중인지 확인한다. 현재 참여자는 참여 이력이 있고 `leftAt == null`인
     * 회원이다
     *
     * @param chatRoomId 채팅방 ID
     * @param memberId   회원 ID
     * @return 현재 참여 중이면 true. 방이 없거나, 참여 이력이 없거나, 이미 나갔으면 false
     */
    boolean isCurrentParticipant(Long chatRoomId, Long memberId);
}
