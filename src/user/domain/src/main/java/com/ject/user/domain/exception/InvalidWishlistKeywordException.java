package com.ject.user.domain.exception;

import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.core.exception.DomainException;

/**
 * 키워드 형식 오류. 명세에 전용 코드가 없고 api 검증(@Size)과 같은 실패라 COMMON_001로 맞춘다.
 */
public class InvalidWishlistKeywordException extends DomainException {

    public InvalidWishlistKeywordException(String message) {
        super(CommonErrorCode.INVALID_INPUT, message);
    }
}
