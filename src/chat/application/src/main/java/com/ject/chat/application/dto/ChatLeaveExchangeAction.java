package com.ject.chat.application.dto;

/**
 * CH-7 나가기 처리 중 {@code ChatExchangePort#leave} 호출로 받는 약속·교환 재판정 결과 종류
 */
public enum ChatLeaveExchangeAction {

    /**
     * exchange 상태를 바꾸지 않음 (확정 약속 없음, 이미 결과가 정해짐)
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
