package com.ject.common.event.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 다른 파트가 알림을 요청할 때 발행한다. 문구 생성 · 저장 · 푸시 · 예약은 알림이 담당한다 (결정 B2).
 *
 * @param senderId        보낸 회원 id, 시스템 알림이면 null
 * @param target          알림을 눌렀을 때 이동할 대상, 없으면 null
 * @param params          문구 생성용 값, null이면 빈 값으로 처리
 * @param scheduledAt     예약 발송 시각, 바로 보내면 null
 * @param scheduleKey     예약 취소 · 재예약용 키, 예약이 아니면 null
 * @param notificationKey 즉시 알림 중복 저장 · 재발송을 막는 멱등 키, 없으면 null (#222)
 * @param pushReceiverIds receiverIds 중 실제로 푸시를 받을 사람, null이면 receiverIds 전체 (#222)
 */
public record NotificationRequested(
        NotificationType type,
        List<Long> receiverIds,
        Long senderId,
        Target target,
        Map<String, String> params,
        Instant scheduledAt,
        String scheduleKey,
        String notificationKey,
        List<Long> pushReceiverIds
) {

    /** 문장 뒤에 붙일 교환글 제품명의 params 키 */
    public static final String PRODUCT_NAME = "productName";

    /** 운영 안내 알림의 종류({@link OperationNoticeKind} 이름) params 키 */
    public static final String OPERATION_NOTICE_KIND = "operationNoticeKind";

    public NotificationRequested {
        Objects.requireNonNull(type);
        receiverIds = List.copyOf(receiverIds);
        params = params == null ? Map.of() : Map.copyOf(params);
        pushReceiverIds = pushReceiverIds == null ? receiverIds : List.copyOf(pushReceiverIds);
    }

    /**
     * 알림 멱등 키 · 푸시 수신자 구분이 없던 기존 7개 인자 호출과의 호환 생성자. receiverIds 전체를 푸시 대상으로 본다 (#222)
     */
    public NotificationRequested(
            NotificationType type,
            List<Long> receiverIds,
            Long senderId,
            Target target,
            Map<String, String> params,
            Instant scheduledAt,
            String scheduleKey
    ) {
        this(type, receiverIds, senderId, target, params, scheduledAt, scheduleKey, null, receiverIds);
    }

    /**
     * 알림은 보내지 않고 그 키로 걸린 예약만 취소하는 요청을 만든다. 받을 사람이 없으므로 listener가 취소 뒤
     * 수행하는 즉시 dispatch는 조용히 끝난다. 두 예약 키를 모두 취소해야 하면 키마다 따로 발행한다 (#222)
     */
    public static NotificationRequested cancelSchedule(NotificationType type, String scheduleKey) {
        Objects.requireNonNull(scheduleKey);
        return new NotificationRequested(type, List.of(), null, null, null, null, scheduleKey);
    }

    public record Target(NotificationTargetType type, Long id) {
    }
}
