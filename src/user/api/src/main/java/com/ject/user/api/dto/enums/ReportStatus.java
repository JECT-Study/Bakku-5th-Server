package com.ject.user.api.dto.enums;

/**
 * 신고 처리 상태 (운영 전용).
 */
public enum ReportStatus {
    /** 아직 처리하지 않음 */
    PENDING,
    /** 처리 완료 (조치하지 않기로 한 것도 포함) */
    RESOLVED
}
