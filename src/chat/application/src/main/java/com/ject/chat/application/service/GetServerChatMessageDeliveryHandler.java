package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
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

/**
 * 서버(SYSTEM·CARD) 메시지 변경 커밋 뒤 발행용 조회. 서버 메시지라 발신자 검증이 없고, 메시지의 방을 기준으로
 * 현재 참여자(leftAt == null)만 수신자로 반환한다 (#204, AC-6)
 */
@Service
@RequiredArgsConstructor
public class GetServerChatMessageDeliveryHandler
        implements QueryHandler<GetServerChatMessageDeliveryQuery, ChatMessageDeliveryResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;

    @Override
    @Transactional(readOnly = true)
    public ChatMessageDeliveryResult handle(GetServerChatMessageDeliveryQuery query) {
        ChatMessage message = chatMessageRepository.findById(query.messageId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.MESSAGE_NOT_IN_ROOM));
        ChatRoom room = chatRoomRepository.findById(message.getChatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));

        return new ChatMessageDeliveryResult(ChatMessageResultMapper.toResult(message), currentRecipientsOf(room));
    }

    private static List<Long> currentRecipientsOf(ChatRoom room) {
        return room.getParticipants().stream()
                .filter(participant -> !participant.hasLeft())
                .map(ChatParticipant::getMemberId)
                .toList();
    }
}
