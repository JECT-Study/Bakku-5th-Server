package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;

public class DuplicateWishlistKeywordException extends DomainException {

    public DuplicateWishlistKeywordException(String keyword) {
        super(UserErrorCode.DUPLICATE_WISHLIST_KEYWORD, "이미 등록한 키워드입니다. keyword=" + keyword);
    }
}
