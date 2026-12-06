package com.ject.chat.application.service;

import com.ject.chat.application.contract.ChatRoomParticipantLookup;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * {@link ChatRoomParticipantLookup}의 구현체. 다른 BC가 채팅방의 현재 참여자 여부를 조회할 수 있도록 제공하는
 * 공개 계약 서비스다 (#302)
 */
@Service
@RequiredArgsConstructor
public class ChatRoomParticipantLookupService implements ChatRoomParticipantLookup {

    private final ChatRoomRepository chatRoomRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean isCurrentParticipant(Long chatRoomId, Long memberId) {
        Optional<ChatRoom> chatRoom = chatRoomRepository.findById(chatRoomId);
        return chatRoom.map(room -> room.isCurrentParticipant(memberId)).orElse(false);
    }
}
