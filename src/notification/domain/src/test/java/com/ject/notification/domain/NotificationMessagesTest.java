package com.ject.notification.domain;

import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.notification.domain.domain.NotificationContent;
import com.ject.notification.domain.domain.NotificationMessages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationMessagesTest {

    @Test
    @DisplayName("제목은 보낸 회원 닉네임, 내용은 제품명과 종류별 문장이다")
    void content() {
        // when
        NotificationContent content = NotificationMessages.content(NotificationType.EXCHANGE_REQUESTED,
                "하치와레러버", "포켓몬 카드");

        // then
        assertEquals("하치와레러버", content.title());
        assertEquals("[포켓몬 카드] 교환 요청이 왔어요", content.body());
    }

    @Test
    @DisplayName("제품명이 없으면 문장만 쓴다")
    void contentWithoutProduct() {
        // when
        NotificationContent content = NotificationMessages.content(NotificationType.EXCHANGE_CONFIRMATION,
                "하치와레러버", " ");

        // then
        assertEquals("교환은 잘 하셨나요?", content.body());
    }

    @Test
    @DisplayName("채팅 메시지만 알림 목록에 저장하지 않는다")
    void savesToList() {
        assertFalse(NotificationMessages.savesToList(NotificationType.CHAT_MESSAGE));
        assertTrue(NotificationMessages.savesToList(NotificationType.APPOINTMENT_PROPOSED));
        assertTrue(NotificationMessages.savesToList(NotificationType.POST_UPDATED));
    }

    @Test
    @DisplayName("약속 제안 만료는 제안한 쪽 · 받은 쪽에 같은 문장으로 보낸다")
    void appointmentProposalExpired() {
        // given & when
        NotificationContent content = NotificationMessages.content(
                NotificationType.APPOINTMENT_PROPOSAL_EXPIRED, "쿠로미덕후", null);

        // then
        assertTrue(NotificationMessages.isSupported(NotificationType.APPOINTMENT_PROPOSAL_EXPIRED));
        assertEquals("쿠로미덕후", content.title());
        assertEquals("약속 제안이 만료됐어요", content.body());
        assertTrue(NotificationMessages.savesToList(NotificationType.APPOINTMENT_PROPOSAL_EXPIRED));
    }

    @Test
    @DisplayName("출시 후 알림은 아직 문장이 없어 보내지 않는다")
    void unsupported() {
        assertFalse(NotificationMessages.isSupported(NotificationType.WISHLIST_KEYWORD));
        assertThrows(IllegalArgumentException.class,
                () -> NotificationMessages.content(NotificationType.WISHLIST_KEYWORD, null, null));
    }

    @Test
    @DisplayName("운영 안내는 상대방이 없어 제목에 서비스 이름을 쓰고, 종류별 문장을 쓴다")
    void operationNotice() {
        assertTrue(NotificationMessages.isSupported(NotificationType.OPERATION_NOTICE));

        NotificationContent restricted = NotificationMessages.operationNotice(OperationNoticeKind.RESTRICTED, null);
        assertEquals("바꾸", restricted.title());
        assertEquals("이용약관 위반으로 서비스 이용이 제한됐어요", restricted.body());

        NotificationContent postDeleted =
                NotificationMessages.operationNotice(OperationNoticeKind.POST_DELETED, "포켓몬 카드");
        assertEquals("바꾸", postDeleted.title());
        assertEquals("[포켓몬 카드] 신고가 접수돼 게시글이 삭제됐어요", postDeleted.body());
    }

    @Test
    @DisplayName("운영 안내 종류가 없으면 문장을 만들지 않는다")
    void operationNoticeWithoutKind() {
        assertThrows(IllegalArgumentException.class, () -> NotificationMessages.operationNotice(null, null));
    }
}
