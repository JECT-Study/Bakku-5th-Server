package com.ject.chat.application.event;

/**
 * chat 메시지 변경 트랜잭션이 실제로 반영한 변경 종류 (#204)
 */
public enum ChatMessageChangeType {

    /**
     * 새 메시지 행이 저장됨
     */
    CREATED,

    /**
     * 기존 메시지 행(CARD terminal 전이)이 갱신됨
     */
    UPDATED
}
