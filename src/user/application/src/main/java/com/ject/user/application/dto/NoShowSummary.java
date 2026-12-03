package com.ject.user.application.dto;

/**
 * 내 프로필의 노쇼 요약 (G-03-1 동작 5). 건별 목록은 MB-8.
 *
 * @param confirmedCount 인정된 노쇼 수
 * @param pendingCount   상대가 지목했지만 운영자가 아직 판단하지 않은 수
 */
public record NoShowSummary(int confirmedCount, int pendingCount) {
}
