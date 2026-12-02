package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomNotificationInfo;
import com.ject.chat.application.query.ExchangeChatRoomQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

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
}
