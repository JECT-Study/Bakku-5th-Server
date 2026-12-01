package com.ject.user.domain.domain;

/**
 * 신고 처리 상태 (PM 12/02). 관리자 페이지(H)가 없는 동안 운영 전용 경로에서 바꾼다.
 */
public enum ReportStatus {
    /** 아직 처리하지 않음 */
    PENDING,
    /** 처리 완료 (조치하지 않기로 한 것도 포함) */
    RESOLVED
}
