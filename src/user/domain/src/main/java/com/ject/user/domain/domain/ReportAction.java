package com.ject.user.domain.domain;

/**
 * 신고를 처리하며 취한 조치 (A-03-1). 경고 횟수는 {@link #WARNED} 기록을 센다.
 */
public enum ReportAction {
    /** 위반이 아니어서 조치하지 않음 */
    NONE,
    /** 경고 */
    WARNED,
    /** 기간 이용 제한 */
    RESTRICTED,
    /** 영구 정지 */
    BANNED,
    /** 신고된 글 · 첨부 아이템 삭제 */
    CONTENT_DELETED
}
