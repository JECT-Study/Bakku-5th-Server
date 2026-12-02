package com.ject.chat.application.dto;

/**
 * chat BC가 보는 게시글 상태. post BC {@code PostBrief}의 원시 문자열 상태를 이 enum으로 변환한다
 */
public enum ChatPostStatus {
    AVAILABLE,
    RESERVED,
    COMPLETED,
    DELETED
}
