package com.ject.common.event.notification;

/**
 * 운영 안내 알림({@link NotificationType#OPERATION_NOTICE})의 종류. 종류마다 문장과 누르면 가는 화면이 다르다 (X-01-1 운영 안내 표).
 */
public enum OperationNoticeKind {

    /** 신고된 게시글을 운영자가 삭제함 → 내 게시글 */
    POST_DELETED,

    /** 경고를 받음 → 내 프로필 */
    WARNED,

    /** 경고가 취소됨 → 내 프로필 */
    WARNING_CANCELED,

    /** 기간 이용이 제한됨 → 내 프로필 */
    RESTRICTED,

    /** 영구 정지됨 → 내 프로필 */
    BANNED,

    /** 이용 제한이 해제됨 → 내 프로필 */
    RESTRICTION_LIFTED,

    /** 노쇼로 인정됨 → 내 프로필 (노쇼 기록 화면은 출시 후라 이용 상태까지만 보인다) */
    NO_SHOW_RECORDED,

    /** 노쇼 인정이 취소됨 → 내 프로필 */
    NO_SHOW_CANCELED,

    /** 자동 완료 · 답이 엇갈린 완료를 운영자가 되돌림 → 그 채팅방 */
    EXCHANGE_COMPLETION_REVERTED
}
