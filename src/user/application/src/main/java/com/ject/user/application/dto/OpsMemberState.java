package com.ject.user.application.dto;

import java.time.Instant;

/**
 * 운영자가 조치를 판단할 때 보는 회원 상태 (운영 전용, PM 12/02 · 요청 5 "경고 2회 7일 제한 · 3회 영구 정지 누적용").
 * DB를 직접 보지 않고 운영 경로에서 확인하도록 둔다.
 *
 * @param status          ACTIVE · RESTRICTED · BANNED · WITHDRAWN
 * @param restrictedUntil 기간 이용 제한이 풀리는 시각, 제한 중이 아니면 null
 * @param warningCount    누적 경고 횟수 (A-03-1)
 * @param noShow          인정된 노쇼 · 확인 중인 노쇼
 * @param mannerScore     화면에 보이는 매너 지표
 */
public record OpsMemberState(Long memberId, String status, Instant restrictedUntil, int warningCount,
                             NoShowSummary noShow, int completedCount, int mannerScore, Instant createdAt) {
}
