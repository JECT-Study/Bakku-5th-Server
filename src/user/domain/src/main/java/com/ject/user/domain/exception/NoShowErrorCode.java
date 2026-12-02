package com.ject.user.domain.exception;

import com.ject.common.core.exception.ErrorCode;

/**
 * 노쇼 에러 코드. 운영 전용 경로에서만 쓰고 앱 화면에는 나가지 않는다.
 */
public enum NoShowErrorCode implements ErrorCode {

    NO_SHOW_NOT_FOUND("NOSHOW_001", 404, "인정된 노쇼 기록을 찾을 수 없습니다.");

    private final String code;
    private final int status;
    private final String message;

    NoShowErrorCode(String code, int status, String message) {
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
