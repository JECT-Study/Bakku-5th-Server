package com.ject.notification.application.contract;

/**
 * 다른 BC가 회원의 키워드 알림 토글 상태를 조회하는 계약 (G-06-1)
 */
public interface WishlistKeywordNotificationQuery {

    /**
     * 키워드 알림이 켜져 있는지. 한 번도 바꾸지 않은 회원은 켜짐이다
     */
    boolean isEnabledFor(Long memberId);
}
