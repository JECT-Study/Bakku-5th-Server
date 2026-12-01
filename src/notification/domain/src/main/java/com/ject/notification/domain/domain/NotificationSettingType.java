package com.ject.notification.domain.domain;

import com.ject.common.event.notification.NotificationType;

/**
 * 설정 &gt; 알림의 토글 종류 (NT-5 · NT-6). 끄면 그 종류의 푸시를 보내지 않고, 앱 안 알림 목록 저장은 그대로 둔다 (X-01-1).
 */
public enum NotificationSettingType {

    /** 교환 요청이 왔을 때 */
    EXCHANGE_REQUEST,

    /** 채팅 메시지 */
    CHAT,

    /** 약속 제안 · 확정 · 거절 · 취소 · 약속 전 알림 */
    APPOINTMENT,

    /** 위시리스트 키워드에 맞는 글이 올라왔을 때 */
    WISHLIST_KEYWORD,

    /** 지금 바로 교환 반복 안내 */
    NOW_EXCHANGE_REPEAT,

    /** 마케팅 정보 수신 동의. 값은 회원 쪽(MB-7)에 있어 알림 설정으로 저장하지 않는다 */
    MARKETING;

    /**
     * 알림 설정 테이블에 저장하는 종류인지. 마케팅만 회원 쪽 값을 그대로 읽고 쓴다.
     */
    public boolean isStored() {
        return this != MARKETING;
    }

    /**
     * 알림 종류를 끌 수 있는 토글. 토글이 없는 종류는 설정과 관계없이 보낸다.
     *
     * <p>운영 안내는 꼭 알아야 하는 안내라 끌 수 없다. 교환 확인 질문 · 자동 완료 · 정보 변동(글 수정 · 삭제)은
     * 어느 토글에 넣을지 기획에 정해진 바가 없어 묶지 않았다.
     *
     * @return 끌 수 있는 토글, 없으면 null
     */
    public static NotificationSettingType of(NotificationType type) {
        return switch (type) {
            case EXCHANGE_REQUESTED -> EXCHANGE_REQUEST;
            case CHAT_MESSAGE -> CHAT;
            case APPOINTMENT_PROPOSED, APPOINTMENT_CONFIRMED, APPOINTMENT_REJECTED, APPOINTMENT_CANCELED,
                 APPOINTMENT_REOPENED, APPOINTMENT_PROPOSAL_AUTO_CANCELED, APPOINTMENT_CHANGE_PROPOSED,
                 APPOINTMENT_PROPOSAL_EXPIRED, APPOINTMENT_REMINDER -> APPOINTMENT;
            case WISHLIST_KEYWORD -> WISHLIST_KEYWORD;
            case NOW_EXCHANGE_REPEAT -> NOW_EXCHANGE_REPEAT;
            default -> null;
        };
    }
}
