package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;
import com.ject.user.domain.domain.WishlistKeyword;

public class WishlistKeywordLimitException extends DomainException {

    public WishlistKeywordLimitException(Long memberId) {
        super(UserErrorCode.WISHLIST_KEYWORD_LIMIT, "위시리스트 키워드는 " + WishlistKeyword.MAX_COUNT
                + "개까지 등록할 수 있습니다. memberId=" + memberId);
    }
}
