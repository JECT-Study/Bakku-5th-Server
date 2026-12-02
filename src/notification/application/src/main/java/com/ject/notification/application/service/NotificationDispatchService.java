package com.ject.notification.application.service;

import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.notification.application.dto.PushMessage;
import com.ject.notification.application.port.BlockRelationPort;
import com.ject.notification.application.port.MemberNicknamePort;
import com.ject.notification.application.port.NotificationRepository;
import com.ject.notification.application.port.NotificationSettingRepository;
import com.ject.notification.application.port.PushSender;
import com.ject.notification.application.port.PushTokenCleanupPort;
import com.ject.notification.application.port.PushTokenPort;
import com.ject.notification.domain.domain.Notification;
import com.ject.notification.domain.domain.NotificationContent;
import com.ject.notification.domain.domain.NotificationMessages;
import com.ject.notification.domain.domain.NotificationSettingType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 다른 파트의 알림 요청을 받는 사람별 알림으로 만들어 저장하고 푸시를 보낸다. 문장 · 저장 여부는 알림 쪽이 정한다 (결정 B2).
 */
@Service
public class NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final MemberNicknamePort memberNicknamePort;
    private final BlockRelationPort blockRelationPort;
    private final PushTokenPort pushTokenPort;
    private final PushTokenCleanupPort pushTokenCleanupPort;
    private final PushSender pushSender;

    public NotificationDispatchService(NotificationRepository notificationRepository,
                                       NotificationSettingRepository notificationSettingRepository,
                                       MemberNicknamePort memberNicknamePort, BlockRelationPort blockRelationPort,
                                       PushTokenPort pushTokenPort, PushTokenCleanupPort pushTokenCleanupPort,
                                       PushSender pushSender) {
        this.notificationRepository = notificationRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.memberNicknamePort = memberNicknamePort;
        this.blockRelationPort = blockRelationPort;
        this.pushTokenPort = pushTokenPort;
        this.pushTokenCleanupPort = pushTokenCleanupPort;
        this.pushSender = pushSender;
    }

    /**
     * 요청한 쪽 트랜잭션이 커밋된 뒤 불리므로 새 트랜잭션을 연다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void dispatch(NotificationRequested request) {
        if (request.receiverIds().isEmpty()) {
            // 예약 취소만을 표현하는 요청 (NotificationRequested.cancelSchedule). 알림 없이 조용히 끝난다 (#222)
            return;
        }
        if (!NotificationMessages.isSupported(request.type())) {
            log.warn("아직 보내지 않는 알림 종류라 건너뜀. type={}", request.type());
            return;
        }
        List<Long> receiverIds = receiversOf(request);
        if (receiverIds.isEmpty()) {
            return;
        }
        NotificationContent content = contentOf(request);
        if (content == null) {
            return;
        }
        NotificationTargetType targetType = request.target() == null ? null : request.target().type();
        Long targetId = request.target() == null ? null : request.target().id();

        List<Long> pushTargetIds = pushEligibleAmong(receiverIds, request.pushReceiverIds());
        if (NotificationMessages.savesToList(request.type())) {
            List<Notification> candidates = receiverIds.stream()
                    .map(receiverId -> Notification.create(receiverId, request.type(), content, targetType, targetId,
                            request.notificationKey()))
                    .toList();
            List<Notification> newlySaved = notificationRepository.saveNewByNotificationKey(candidates);
            Set<Long> newlySavedReceiverIds = newlySaved.stream().map(Notification::getReceiverId)
                    .collect(Collectors.toSet());
            pushTargetIds = pushTargetIds.stream().filter(newlySavedReceiverIds::contains).toList();
        }
        pushTargetIds = pushAllowedReceivers(request.type(), pushTargetIds);
        if (pushTargetIds.isEmpty()) {
            return;
        }
        push(pushTargetIds, new PushMessage(request.type(), content.title(), content.body(), targetType, targetId));
    }

    /**
     * 운영 안내는 종류별 문장과 서비스 이름 제목을 쓰고, 그 밖의 알림은 상대방 닉네임을 제목으로 쓴다 (X-01-1).
     *
     * @return 보낼 수 없는 요청이면 null
     */
    private NotificationContent contentOf(NotificationRequested request) {
        String productName = request.params().get(NotificationRequested.PRODUCT_NAME);
        if (request.type() == NotificationType.OPERATION_NOTICE) {
            OperationNoticeKind kind = operationNoticeKindOf(request);
            if (kind == null) {
                return null;
            }
            return NotificationMessages.operationNotice(kind, productName);
        }
        if (request.senderId() == null) {
            log.warn("제목에 넣을 상대방(senderId)이 없어 건너뜀. type={}, receiverIds={}", request.type(),
                    request.receiverIds());
            return null;
        }
        return NotificationMessages.content(request.type(), memberNicknamePort.getNickname(request.senderId()),
                productName);
    }

    private OperationNoticeKind operationNoticeKindOf(NotificationRequested request) {
        String name = request.params().get(NotificationRequested.OPERATION_NOTICE_KIND);
        for (OperationNoticeKind kind : OperationNoticeKind.values()) {
            if (kind.name().equals(name)) {
                return kind;
            }
        }
        log.warn("운영 안내 종류(params.{})가 없거나 알 수 없어 건너뜀. kind={}, receiverIds={}",
                NotificationRequested.OPERATION_NOTICE_KIND, name, request.receiverIds());
        return null;
    }

    /**
     * 받을 사람 중 이벤트가 전달한 푸시 허용 수신자만 남긴다. 방 알림이 꺼진 수신자는 앱 내 목록에는 남지만
     * 푸시 대상에서는 빠진다 (#222)
     */
    private static List<Long> pushEligibleAmong(List<Long> receiverIds, List<Long> pushReceiverIds) {
        Set<Long> pushEligible = Set.copyOf(pushReceiverIds);
        return receiverIds.stream().filter(pushEligible::contains).toList();
    }

    /**
     * 보낸 회원 자신과 보낸 회원과 차단 관계인 회원은 받지 않는다.
     * 약속 취소는 차단으로 확정 약속이 취소될 때도 보내야 해서 차단을 확인하지 않는다 (X-01-1, 결정 A13).
     * 운영 안내는 운영자가 보내는 꼭 알아야 하는 안내라 차단을 확인하지 않고, 상대방이 없으면 거를 상대도 없다.
     */
    private List<Long> receiversOf(NotificationRequested request) {
        Long senderId = request.senderId();
        if (senderId == null) {
            return request.receiverIds().stream().distinct().toList();
        }
        Set<Long> blocked = ignoresBlock(request.type())
                ? Set.of()
                : Set.copyOf(blockRelationPort.getBlockRelatedMemberIds(senderId));
        return request.receiverIds().stream()
                .filter(receiverId -> !receiverId.equals(senderId) && !blocked.contains(receiverId))
                .distinct()
                .toList();
    }

    private static boolean ignoresBlock(NotificationType type) {
        return type == NotificationType.APPOINTMENT_CANCELED || type == NotificationType.OPERATION_NOTICE;
    }

    /**
     * 설정 &gt; 알림에서 그 종류를 끈 회원은 푸시를 받지 않는다. 알림 목록 저장은 설정과 관계없이 남긴다 (NT-5 · NT-6).
     * 토글이 없는 종류(운영 안내 · 교환 확인 · 정보 변동 등)는 그대로 보낸다.
     */
    private List<Long> pushAllowedReceivers(NotificationType type, List<Long> receiverIds) {
        NotificationSettingType settingType = NotificationSettingType.of(type);
        if (settingType == null) {
            return receiverIds;
        }
        Set<Long> disabled = Set.copyOf(notificationSettingRepository.findDisabledMemberIds(settingType, receiverIds));
        if (disabled.isEmpty()) {
            return receiverIds;
        }
        return receiverIds.stream().filter(receiverId -> !disabled.contains(receiverId)).toList();
    }

    /**
     * 푸시가 실패해도 알림 목록 저장은 남긴다.
     * 더 쓸 수 없는 토큰(앱 삭제 등)은 기기 행을 지워 다음부터 보내지 않는다.
     */
    private void push(List<Long> receiverIds, PushMessage message) {
        try {
            List<String> pushTokens = pushTokenPort.getPushTokens(receiverIds);
            if (pushTokens.isEmpty()) {
                return;
            }
            List<String> unusable = pushSender.send(pushTokens, message);
            if (!unusable.isEmpty()) {
                pushTokenCleanupPort.deletePushTokens(unusable);
                log.info("더 쓸 수 없는 기기 토큰 정리. count={}", unusable.size());
            }
        } catch (RuntimeException e) {
            log.warn("푸시 발송 실패. type={}, receiverIds={}", message.type(), receiverIds, e);
        }
    }
}
