package com.ject.user.domain;

import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportReason;
import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.domain.domain.ReportTargetType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportResolutionTest {

    private static final Instant REPORTED_AT = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");

    @Test
    @DisplayName("새 신고는 처리 전 상태다")
    void pendingWhenCreated() {
        Report report = memberReport();

        assertEquals(ReportStatus.PENDING, report.getStatus());
        assertNull(report.getAction());
        assertNull(report.getResolvedAt());
    }

    @Test
    @DisplayName("처리하면 조치 · 처리 시각 · 메모가 남는다")
    void resolve() {
        Report report = memberReport();

        boolean warningCanceled = report.resolve(ReportAction.WARNED, "  욕설 확인  ", NOW);

        assertFalse(warningCanceled);
        assertEquals(ReportStatus.RESOLVED, report.getStatus());
        assertEquals(ReportAction.WARNED, report.getAction());
        assertEquals(NOW, report.getResolvedAt());
        assertEquals("욕설 확인", report.getMemo());
    }

    @Test
    @DisplayName("메모가 비어 있으면 저장하지 않는다")
    void resolveWithBlankMemo() {
        Report report = memberReport();

        report.resolve(ReportAction.NONE, "   ", NOW);

        assertNull(report.getMemo());
    }

    @Test
    @DisplayName("경고였다가 다른 조치로 바뀌면 경고가 취소된 것으로 알린다")
    void warningCanceled() {
        Report report = memberReport();
        report.resolve(ReportAction.WARNED, null, NOW);

        boolean warningCanceled = report.resolve(ReportAction.NONE, "오해였음", NOW.plusSeconds(60));

        assertTrue(warningCanceled);
        assertEquals(ReportAction.NONE, report.getAction());
        assertEquals(NOW.plusSeconds(60), report.getResolvedAt());
    }

    @Test
    @DisplayName("경고를 다시 경고로 처리하면 취소가 아니다")
    void warningKept() {
        Report report = memberReport();
        report.resolve(ReportAction.WARNED, null, NOW);

        assertFalse(report.resolve(ReportAction.WARNED, "메모만 수정", NOW.plusSeconds(60)));
    }

    @Test
    @DisplayName("경고가 아니었으면 조치를 바꿔도 취소가 아니다")
    void notWarnedBefore() {
        Report report = memberReport();
        report.resolve(ReportAction.NONE, null, NOW);

        assertFalse(report.resolve(ReportAction.BANNED, null, NOW.plusSeconds(60)));
    }

    private static Report memberReport() {
        return Report.create(1L, ReportTargetType.MEMBER, 2L, ReportReason.INAPPROPRIATE_CONTENT, null, REPORTED_AT);
    }
}
