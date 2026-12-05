package com.ject.exchange.infrastructure.adapter;

import com.ject.chat.application.command.ChatRoomCommand;
import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomLinkStatus;
import com.ject.chat.application.dto.ChatRoomNotificationInfo;
import com.ject.chat.application.query.ExchangeChatRoomQuery;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.exchange.application.dto.dto.ChatRoomInfo;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;
import com.ject.exchange.application.port.ChatRoomPort;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * chat BC의 application 공개 계약(ChatRoomCommand · ExchangeChatRoomQuery)을 호출해 exchange 관점의
 * {@link ChatRoomInfo}로 매핑한다. 잠금·조회·생성은 호출한 exchange transaction 안에서 그대로 실행된다
 */
@Component
@RequiredArgsConstructor
public class ChatRoomAdapter implements ChatRoomPort {

    /** {@code NotificationMessages.PRODUCT_NAME}과 같은 값. notification 모듈에 의존하지 않으려고 문자열로 공유한다 */
    private static final String PRODUCT_NAME_PARAM = "productName";

    private final ChatRoomCommand chatRoomCommand;
    private final ExchangeChatRoomQuery exchangeChatRoomQuery;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public ChatRoomInfo lockAndFind(Long postId, Long requesterId) {
        return toChatRoomInfo(chatRoomCommand.lockAndFind(postId, requesterId));
    }

    @Override
    public Long create(Long exchangeId, Long postId, Long requesterId, Long ownerId) {
        return chatRoomCommand.create(exchangeId, postId, requesterId, ownerId);
    }

    /**
     * 새로 만든 방은 두 참여자 모두 방 알림이 기본 켜짐(ChatParticipant.create())이라 게시자를 바로 푸시
     * 대상으로 넣는다. 발행은 호출한 교환 Command의 트랜잭션 안에서 이뤄진다 (AC-1, #222)
     */
    @Override
    public Long createAndNotify(Long exchangeId, Long postId, Long requesterId, Long ownerId, String productName) {
        Long chatRoomId = create(exchangeId, postId, requesterId, ownerId);
        Map<String, String> params = productName == null ? Map.of() : Map.of(PRODUCT_NAME_PARAM, productName);
        eventPublisher.publishEvent(new NotificationRequested(NotificationType.EXCHANGE_REQUESTED,
                List.of(ownerId), requesterId,
                new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, chatRoomId), params, null, null,
                "exchange:" + exchangeId + ":requested", List.of(ownerId)));
        return chatRoomId;
    }

    @Override
    public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
        return exchangeChatRoomQuery.findChatRoomIdByExchangeId(exchangeId);
    }

    @Override
    public Optional<ChatRoomNotificationSetting> findNotificationSettingByExchangeId(Long exchangeId) {
        return exchangeChatRoomQuery.findNotificationInfoByExchangeId(exchangeId)
                .map(ChatRoomAdapter::toNotificationSetting);
    }

    @Override
    public Map<Long, ChatRoomInfo> findAllLinksByExchangeIds(Collection<Long> exchangeIds, Long memberId) {
        return exchangeChatRoomQuery.findChatRoomLinksByExchangeIds(exchangeIds, memberId).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> toChatRoomInfo(entry.getValue())));
    }

    private static ChatRoomNotificationSetting toNotificationSetting(ChatRoomNotificationInfo info) {
        return new ChatRoomNotificationSetting(info.chatRoomId(), info.participants().stream()
                .map(participant -> new ChatRoomNotificationSetting.ParticipantNotificationSetting(
                        participant.memberId(), participant.notificationEnabled()))
                .toList());
    }

    private static ChatRoomInfo toChatRoomInfo(ChatRoomLink link) {
        return new ChatRoomInfo(link.exchangeId(), link.chatRoomId(), toStatus(link.status()));
    }

    private static ChatRoomInfo.Status toStatus(ChatRoomLinkStatus status) {
        return switch (status) {
            case ABSENT -> ChatRoomInfo.Status.ABSENT;
            case ACTIVE -> ChatRoomInfo.Status.ACTIVE;
            case LEFT -> ChatRoomInfo.Status.LEFT;
        };
    }
}
