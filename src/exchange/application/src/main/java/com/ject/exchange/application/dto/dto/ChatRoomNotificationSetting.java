package com.ject.exchange.application.dto.dto;

import java.util.List;

/**
 * exchange 관점에서 본 채팅방의 실제 ID와 참여자별 방 알림 설정. chat BC의 타입에 의존하지 않는다 (#222)
 *
 * @param chatRoomId   채팅방 ID
 * @param participants 현재 참여 중인(나가지 않은) 회원별 방 알림 설정
 */
public record ChatRoomNotificationSetting(Long chatRoomId, List<ParticipantNotificationSetting> participants) {

    public ChatRoomNotificationSetting {
        participants = List.copyOf(participants);
    }

    /**
     * 주어진 회원이 이 방의 알림을 받는지 확인한다. 참여자가 아니거나 나갔으면 false
     */
    public boolean isNotificationEnabledFor(Long memberId) {
        return participants.stream()
                .anyMatch(participant -> participant.memberId().equals(memberId) && participant.notificationEnabled());
    }

    /**
     * 참여자 한 명의 방 알림 설정
     *
     * @param memberId            회원 ID
     * @param notificationEnabled 방 알림 켜짐 여부
     */
    public record ParticipantNotificationSetting(Long memberId, boolean notificationEnabled) {
    }
}
