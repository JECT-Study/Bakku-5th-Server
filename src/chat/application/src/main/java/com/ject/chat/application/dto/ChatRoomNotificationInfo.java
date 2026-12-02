package com.ject.chat.application.dto;

import java.util.List;
import java.util.Optional;

/**
 * 다른 BC가 교환에 연결된 채팅방의 실제 ID와 참여자별 방 알림 설정을 함께 받을 때 쓰는 조회 결과 (#222)
 *
 * @param chatRoomId   채팅방 ID
 * @param participants 현재 참여 중인(나가지 않은) 회원별 방 알림 설정
 */
public record ChatRoomNotificationInfo(Long chatRoomId, List<ParticipantNotification> participants) {

    public ChatRoomNotificationInfo {
        participants = List.copyOf(participants);
    }

    /**
     * 주어진 회원의 방 알림 설정을 찾는다. 참여자가 아니거나 나갔으면 empty
     */
    public Optional<Boolean> notificationEnabledFor(Long memberId) {
        return participants.stream()
                .filter(participant -> participant.memberId().equals(memberId))
                .map(ParticipantNotification::notificationEnabled)
                .findFirst();
    }

    /**
     * 참여자 한 명의 방 알림 설정
     *
     * @param memberId            회원 ID
     * @param notificationEnabled 방 알림 켜짐 여부
     */
    public record ParticipantNotification(Long memberId, boolean notificationEnabled) {
    }
}
