package com.ject.user.api.dto.response;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.ReportPage;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 운영자가 보는 신고 목록 응답 (운영 전용).
 *
 * @param nextCursor 다음 쪽 조회에 넣을 신고 id, 더 없으면 null
 */
public record OpsReportsResponse(List<OpsReport> reports, Long nextCursor, boolean hasNext) {

    /**
     * @param reportedMemberId 신고당한 회원. 교환글 · 첨부 아이템 · 채팅방 신고는 비어 있어, 조치하려면 회원을 직접 지정한다
     */
    public record OpsReport(Long reportId, String status, String action, String targetType, Long targetId,
                            String reason, String detail, Long reporterId, Long reportedMemberId,
                            OffsetDateTime reportedAt, OffsetDateTime resolvedAt, String memo) {
    }

    public static OpsReportsResponse from(ReportPage page, ServiceTime serviceTime) {
        List<OpsReport> reports = page.reports().stream()
                .map(report -> new OpsReport(report.reportId(), report.status(), report.action(),
                        report.targetType(), report.targetId(), report.reason(), report.detail(),
                        report.reporterId(), report.reportedMemberId(), toOffset(serviceTime, report.reportedAt()),
                        toOffset(serviceTime, report.resolvedAt()), report.memo()))
                .toList();
        return new OpsReportsResponse(reports, page.nextCursor(), page.hasNext());
    }

    private static OffsetDateTime toOffset(ServiceTime serviceTime, Instant instant) {
        return instant == null ? null : serviceTime.toOffset(instant);
    }
}
