package com.ject.chat.application.service;

import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * STOMP SUBSCRIBE 시점에 현재 참여 여부를 읽기 전용으로 검증한다 (#187)
 */
@Service
@RequiredArgsConstructor
public class AuthorizeChatSubscriptionHandler {

    private final ChatRoomRepository chatRoomRepository;

    @Transactional(readOnly = true)
    public void authorize(Long memberId, Long chatRoomId) {
        ChatRoom chatRoom = chatRoomRepository.findById(chatRoomId)
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        chatRoom.currentParticipantOf(memberId);
    }
}
