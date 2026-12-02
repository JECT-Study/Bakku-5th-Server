package com.ject.common.event.exchange;

/**
 * 확정 약속이 취소된 원인 (#204)
 */
public enum AppointmentCancellationSource {

    /**
     * 참여자가 직접 약속을 취소함
     */
    DIRECT,

    /**
     * 교환 확인 응답이 못 만남이어서 약속이 취소됨
     */
    NOT_MET,

    /**
     * 채팅방 나가기로 인해 약속이 취소됨
     */
    CHAT_ROOM_LEAVE
}
