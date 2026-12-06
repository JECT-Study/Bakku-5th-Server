package com.ject.notification.domain.domain;

import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;

import java.util.EnumMap;
import java.util.Map;

/**
 * 알림 종류별 문장과 알림 목록 저장 여부 (X-01-1 · P-07-04).
 * 문장은 PD 확정 전이라 기획 표현으로 두고, 확정되면 여기만 바꾼다.
 */
public final class NotificationMessages {

    /** 상대방이 없는 알림(운영 안내)의 푸시 제목 (X-01-1, 11/25) */
    public static final String SERVICE_NAME = "바꾸";

    private static final Map<NotificationType, String> SENTENCES = new EnumMap<>(NotificationType.class);

    private static final Map<OperationNoticeKind, String> OPERATION_SENTENCES =
            new EnumMap<>(OperationNoticeKind.class);

    static {
        SENTENCES.put(NotificationType.EXCHANGE_REQUESTED, "교환 요청이 왔어요");
        SENTENCES.put(NotificationType.CHAT_MESSAGE, "새 메시지가 왔어요");
        SENTENCES.put(NotificationType.APPOINTMENT_PROPOSED, "약속을 제안했어요");
        SENTENCES.put(NotificationType.APPOINTMENT_CONFIRMED, "약속이 확정됐어요");
        SENTENCES.put(NotificationType.APPOINTMENT_REJECTED, "약속 제안을 거절했어요");
        SENTENCES.put(NotificationType.APPOINTMENT_CANCELED, "약속이 취소됐어요");
        SENTENCES.put(NotificationType.APPOINTMENT_REOPENED, "다시 약속을 잡을 수 있어요");
        SENTENCES.put(NotificationType.APPOINTMENT_PROPOSAL_AUTO_CANCELED, "보낸 약속 제안이 취소됐어요");
        SENTENCES.put(NotificationType.APPOINTMENT_PROPOSAL_EXPIRED, "약속 제안이 만료됐어요");
        SENTENCES.put(NotificationType.EXCHANGE_CONFIRMATION, "교환은 잘 하셨나요?");
        SENTENCES.put(NotificationType.POST_UPDATED, "교환글 정보가 바뀌었어요");
        SENTENCES.put(NotificationType.POST_DELETED, "교환글이 삭제됐어요");
        SENTENCES.put(NotificationType.ATTACHED_ITEM_DELETED, "요청에 첨부한 아이템이 삭제됐어요");
        SENTENCES.put(NotificationType.APPOINTMENT_REMINDER, "30분 뒤에 약속이 있어요");
        SENTENCES.put(NotificationType.EXCHANGE_CONFIRMATION_REMINDER, "교환했는지 아직 알려 주지 않았어요");
        SENTENCES.put(NotificationType.AUTO_COMPLETE_SOON, "내일 교환이 자동으로 완료돼요");
        SENTENCES.put(NotificationType.AUTO_COMPLETED, "교환이 자동으로 완료됐어요");

        OPERATION_SENTENCES.put(OperationNoticeKind.POST_DELETED, "신고가 접수돼 게시글이 삭제됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.WARNED, "이용약관 위반으로 경고를 받았어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.WARNING_CANCELED, "경고가 취소됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.RESTRICTED, "이용약관 위반으로 서비스 이용이 제한됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.BANNED, "이용약관 위반으로 계정 이용이 중지됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.RESTRICTION_LIFTED, "서비스 이용 제한이 해제됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.NO_SHOW_RECORDED,
                "노쇼로 기록됐어요. 이의가 있으면 문의하기로 알려주세요");
        OPERATION_SENTENCES.put(OperationNoticeKind.NO_SHOW_CANCELED, "노쇼 기록이 취소됐어요");
        OPERATION_SENTENCES.put(OperationNoticeKind.EXCHANGE_COMPLETION_REVERTED,
                "교환 완료가 취소됐어요. 교환이 이루어지지 않은 것으로 확인됐어요");
    }

    private NotificationMessages() {
    }

    /**
     * 문장이 정해진 종류인지. 운영 안내는 종류별 문장({@link #operationNotice})을 쓰고, 출시 후 알림은 아직 보내지 않는다.
     */
    public static boolean isSupported(NotificationType type) {
        return SENTENCES.containsKey(type) || type == NotificationType.OPERATION_NOTICE;
    }

    /**
     * 채팅 메시지는 푸시로만 보내고 채팅 목록의 안 읽은 수로 확인한다 (X-01-1).
     */
    public static boolean savesToList(NotificationType type) {
        return type != NotificationType.CHAT_MESSAGE;
    }

    /**
     * 제목은 상대방 닉네임이다 (P-07-04).
     *
     * @param productName 교환글 제품명, 없으면 null
     * @throws IllegalArgumentException 문장이 정해지지 않은 종류일 때
     */
    public static NotificationContent content(NotificationType type, String senderNickname, String productName) {
        String sentence = SENTENCES.get(type);
        if (sentence == null) {
            throw new IllegalArgumentException("문장이 정해지지 않은 알림 종류: " + type);
        }
        return new NotificationContent(senderNickname, bodyOf(sentence, productName));
    }

    /**
     * 운영자가 처리한 내용을 알리는 알림이다. 상대방이 없어 제목은 서비스 이름을 쓴다 (X-01-1, 11/25).
     *
     * @param productName 교환글 제품명, 없으면 null
     * @throws IllegalArgumentException 문장이 정해지지 않은 운영 안내 종류일 때
     */
    public static NotificationContent operationNotice(OperationNoticeKind kind, String productName) {
        String sentence = OPERATION_SENTENCES.get(kind);
        if (sentence == null) {
            throw new IllegalArgumentException("문장이 정해지지 않은 운영 안내 종류: " + kind);
        }
        return new NotificationContent(SERVICE_NAME, bodyOf(sentence, productName));
    }

    private static String bodyOf(String sentence, String productName) {
        return productName == null || productName.isBlank() ? sentence : "[" + productName + "] " + sentence;
    }
}
