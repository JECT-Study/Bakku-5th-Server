package com.ject.chat.application.event;

import java.util.Objects;

/**
 * CH-7 명시적 나가기로 참여자 퇴장과 방 저장을 마친 뒤 발행한다. 상대가 이미 나갔으면
 * {@code remainingMemberId}를 null로 두고 나간 회원의 사용자 전역 이벤트만 발행한다. chat api listener가
 * 커밋 뒤 이 변경을 #198 나간 회원의 {@code ROOM_REMOVED(reason=MEMBER_LEFT)}·전체 안 읽은 수와 남은
 * 회원의 {@code COUNTERPART_STATUS_CHANGED(status=LEFT)}·
 * {@code ROOM_STATE_UPDATED(reason=PARTICIPANT_STATUS_CHANGED)}로 매핑해 발행한다 (#210). 기존
 * {@code COUNTERPART_LEFT} 시스템 메시지의 {@link ChatMessageChanged}는 이 이벤트와 별도로 유지한다. chat
 * 나가기 트랜잭션 안에서 발행한다
 *
 * @param remainingMemberId 남아 있는 상대 회원. 상대가 이미 나갔으면 null
 */
public record ChatRoomParticipantLeft(Long chatRoomId, Long leavingMemberId, Long remainingMemberId) {

    public ChatRoomParticipantLeft {
        Objects.requireNonNull(chatRoomId);
        Objects.requireNonNull(leavingMemberId);
    }
}
