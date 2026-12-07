package com.ject.place.domain.exception;

import com.ject.common.core.exception.ErrorCode;

public enum PlaceErrorCode implements ErrorCode {

    PLACE_SEARCH_UNAVAILABLE("PLACE_001", 502, "장소를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");

    private final String code;
    private final int status;
    private final String message;

    PlaceErrorCode(String code, int status, String message) {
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
