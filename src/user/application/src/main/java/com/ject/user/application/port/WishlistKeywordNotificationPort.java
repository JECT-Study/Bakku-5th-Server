package com.ject.user.application.port;

/**
 * 키워드 알림 토글(G-06-1)은 알림 BC가 가지고 있어 조회만 한다.
 */
public interface WishlistKeywordNotificationPort {

    /**
     * 그 회원의 키워드 알림이 켜져 있는지. 한 번도 바꾸지 않았으면 켜짐이다.
     */
    boolean isEnabled(Long memberId);
}
