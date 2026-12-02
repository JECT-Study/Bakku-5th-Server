package com.ject.chat.application.dto;

/**
 * CH-4 요청이 보낸 메시지 타입. 저장 가능한 타입(TEXT, IMAGE) 외에 거부 대상(PLACE, SYSTEM, CARD)도 포함해
 * Handler가 CHAT_006으로 구분해 거부할 수 있게 한다
 */
public enum ChatMessageSendType {
    TEXT,
    IMAGE,
    PLACE,
    SYSTEM,
    CARD
}
