package com.ject.user.application.dto;

import java.time.Instant;
import java.util.List;

/**
 * 운영자가 보는 신고 목록. 오래된 신고부터 담는다.
 *
 * @param nextCursor 다음 쪽 조회에 넣을 신고 id, 더 없으면 null
 */
public record ReportPage(List<ReportItem> reports, Long nextCursor, boolean hasNext) {

    /**
     * @param status           PENDING · RESOLVED
     * @param action           취한 조치, 아직 처리하지 않았으면 null
     * @param reportedMemberId 신고당한 회원. 교환글 · 첨부 아이템 · 채팅방 신고는 아직 비어 있다 (대상 확인은 출시 후, PM 12/02)
     */
    public record ReportItem(Long reportId, String status, String action, String targetType, Long targetId,
                             String reason, String detail, Long reporterId, Long reportedMemberId,
                             Instant reportedAt, Instant resolvedAt, String memo) {
    }
}
