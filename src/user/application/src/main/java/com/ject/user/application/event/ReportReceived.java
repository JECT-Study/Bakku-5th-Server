package com.ject.user.application.event;

import java.time.Instant;

/**
 * 신고가 접수됐다. 운영자 채널 알림(PM 12/04)에 쓰며, 개인정보를 담지 않도록 신고자 · 대상 회원은 넣지 않는다.
 *
 * @param reportId   신고 번호. 운영자가 이 번호로 상세를 조회한다
 * @param targetType 신고 대상 종류 (POST · MEMBER · OFFERED_ITEM · CHAT_ROOM)
 * @param reason     신고 사유 분류
 * @param reportedAt 접수 시각
 */
public record ReportReceived(Long reportId, String targetType, String reason, Instant reportedAt) {
}
