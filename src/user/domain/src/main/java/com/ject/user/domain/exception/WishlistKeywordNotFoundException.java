package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;

public class WishlistKeywordNotFoundException extends DomainException {

    public WishlistKeywordNotFoundException(Long keywordId) {
        super(UserErrorCode.WISHLIST_KEYWORD_NOT_FOUND, "키워드를 찾을 수 없습니다. keywordId=" + keywordId);
    }
}
