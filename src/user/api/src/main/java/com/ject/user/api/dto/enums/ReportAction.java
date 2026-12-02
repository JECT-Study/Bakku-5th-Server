package com.ject.user.api.dto.enums;

/**
 * 신고를 처리하며 취한 조치 (운영 전용, A-03-1).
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
