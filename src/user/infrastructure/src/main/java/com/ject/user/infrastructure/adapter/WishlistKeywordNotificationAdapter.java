package com.ject.user.infrastructure.adapter;

import com.ject.notification.application.contract.WishlistKeywordNotificationQuery;
import com.ject.user.application.port.WishlistKeywordNotificationPort;
import org.springframework.stereotype.Component;

/**
 * 키워드 알림 토글은 알림 BC가 가지고 있어 조회 계약으로 읽는다 (WL-1, G-06-1).
 */
@Component
public class WishlistKeywordNotificationAdapter implements WishlistKeywordNotificationPort {

    private final WishlistKeywordNotificationQuery wishlistKeywordNotificationQuery;

    public WishlistKeywordNotificationAdapter(WishlistKeywordNotificationQuery wishlistKeywordNotificationQuery) {
        this.wishlistKeywordNotificationQuery = wishlistKeywordNotificationQuery;
    }

    @Override
    public boolean isEnabled(Long memberId) {
        return wishlistKeywordNotificationQuery.isEnabledFor(memberId);
    }
}
