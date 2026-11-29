package com.ject.exchange.application.contract;

/**
 * chat BC가 참여자 퇴장 시 호출하는 {@link ChatRoomLeaveCommand} 처리 결과 종류
 */
public enum ChatRoomLeaveAction {

    /**
     * 상태를 바꾸지 않음 (확정 약속 없음, 이미 결과가 정해짐)
     */
    NONE,

    /**
     * 질문 전 확정 약속을 취소함
     */
    APPOINTMENT_CANCELED,

    /**
     * 질문 후 무응답으로 교환·약속을 완료함
     */
    EXCHANGE_COMPLETED
}
