package com.ject.user.application.dto;

import java.util.List;

/**
 * 위시리스트 키워드 목록 (WL-1).
 *
 * @param keywords            등록 순서
 * @param maxCount            등록할 수 있는 수
 * @param notificationEnabled 키워드 알림 토글 상태
 */
public record WishlistKeywords(List<WishlistKeywordItem> keywords, int maxCount, boolean notificationEnabled) {

    public record WishlistKeywordItem(Long keywordId, String keyword) {
    }
}
