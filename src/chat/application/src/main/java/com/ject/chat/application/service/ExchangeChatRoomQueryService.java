package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomLinkStatus;
import com.ject.chat.application.dto.ChatRoomNotificationInfo;
import com.ject.chat.application.query.ExchangeChatRoomQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExchangeChatRoomQueryService implements ExchangeChatRoomQuery {

    private final ChatRoomRepository chatRoomRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
        return chatRoomRepository.findChatRoomIdByExchangeId(exchangeId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChatRoomNotificationInfo> findNotificationInfoByExchangeId(Long exchangeId) {
        return chatRoomRepository.findChatRoomIdByExchangeId(exchangeId)
                .flatMap(chatRoomRepository::findById)
                .map(ExchangeChatRoomQueryService::toNotificationInfo);
    }

    private static ChatRoomNotificationInfo toNotificationInfo(ChatRoom chatRoom) {
        return new ChatRoomNotificationInfo(chatRoom.getId(), chatRoom.getParticipants().stream()
                .filter(participant -> !participant.hasLeft())
                .map(ExchangeChatRoomQueryService::toParticipantNotification)
                .toList());
    }

    private static ChatRoomNotificationInfo.ParticipantNotification toParticipantNotification(
            ChatParticipant participant) {
        return new ChatRoomNotificationInfo.ParticipantNotification(participant.getMemberId(),
                participant.isNotificationEnabled());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ChatRoomLink> findChatRoomLinksByExchangeIds(Collection<Long> exchangeIds, Long memberId) {
        Set<Long> distinctExchangeIds = new LinkedHashSet<>(exchangeIds);
        if (distinctExchangeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, ChatRoom> chatRoomsByExchangeId = chatRoomRepository.findAllByExchangeIdIn(
                distinctExchangeIds, memberId);
        return chatRoomsByExchangeId.entrySet().stream()
                .map(entry -> toChatRoomLink(entry.getKey(), entry.getValue(), memberId))
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(ChatRoomLink::exchangeId, link -> link));
    }

    /**
     * repository가 비참여자 방을 걸러내지 못했을 때를 대비해, 대상 회원이 실제 participant가 아니면 링크를 만들지
     * 않는다 (#287)
     */
    private static Optional<ChatRoomLink> toChatRoomLink(Long exchangeId, ChatRoom chatRoom, Long memberId) {
        return chatRoom.getParticipants().stream()
                .filter(participant -> participant.getMemberId().equals(memberId))
                .findFirst()
                .map(participant -> participant.hasLeft()
                        ? new ChatRoomLink(exchangeId, null, ChatRoomLinkStatus.LEFT)
                        : new ChatRoomLink(exchangeId, chatRoom.getId(), ChatRoomLinkStatus.ACTIVE));
    }
}
