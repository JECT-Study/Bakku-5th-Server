package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetChatMessageDeliveryQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GetChatMessageDeliveryHandler
        implements QueryHandler<GetChatMessageDeliveryQuery, ChatMessageDeliveryResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;

    @Override
    @Transactional(readOnly = true)
    public ChatMessageDeliveryResult handle(GetChatMessageDeliveryQuery query) {
        ChatMessage message = chatMessageRepository.findById(query.messageId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.MESSAGE_NOT_IN_ROOM));
        ChatRoom room = chatRoomRepository.findById(message.getChatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        room.currentParticipantOf(query.senderUserId());

        return new ChatMessageDeliveryResult(ChatMessageResultMapper.toResult(message), currentRecipientsOf(room));
    }

    private static List<Long> currentRecipientsOf(ChatRoom room) {
        return room.getParticipants().stream()
                .filter(participant -> !participant.hasLeft())
                .map(ChatParticipant::getMemberId)
                .toList();
    }
}
