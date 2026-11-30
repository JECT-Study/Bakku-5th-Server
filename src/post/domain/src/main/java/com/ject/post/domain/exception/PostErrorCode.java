package com.ject.post.domain.exception;

import com.ject.common.core.exception.ErrorCode;

public enum PostErrorCode implements ErrorCode {

    POST_NOT_FOUND("POST_001", 404, "삭제됐거나 볼 수 없는 게시글입니다."),
    NOT_POST_AUTHOR("POST_002", 403, "작성자만 할 수 있습니다."),
    POST_RESERVED("POST_003", 409, "약속이 잡힌 글은 수정할 수 없습니다."),
    POST_COMPLETED("POST_004", 409, "교환이 완료된 글입니다."),
    INVALID_IMAGE_KEY("POST_005", 400, "사용할 수 없는 이미지입니다."),
    RESTRICTED_MEMBER("POST_006", 403, "이용이 제한된 회원입니다."),
    CONFLICT("POST_007", 409, "다른 변경이 먼저 반영되어 처리할 수 없습니다."),
    INVALID_STATUS("POST_008", 409, "지금 상태에서는 바꿀 수 없는 글입니다."),
    INVALID_KEYWORD("POST_009", 400, "검색어는 띄어쓰기와 #을 빼고 1~30자여야 합니다."),
    INVALID_TAG_KEYWORD("POST_010", 400, "태그 검색어는 띄어쓰기와 #을 빼고 1~20자여야 합니다."),
    MEMBER_POSTS_BLOCKED("POST_011", 403, "차단 관계인 회원의 게시글은 볼 수 없습니다.");

    private final String code;
    private final int status;
    private final String message;

    PostErrorCode(String code, int status, String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public int getStatus() {
        return status;
    }
}
