package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetChatRoomDetailHandler implements QueryHandler<GetChatRoomDetailQuery, ChatRoomDetailResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomDetailAssembler chatRoomDetailAssembler;

    @Override
    @Transactional(readOnly = true)
    public ChatRoomDetailResult handle(GetChatRoomDetailQuery query) {
        ChatRoom chatRoom = chatRoomRepository.findById(query.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        ChatParticipant viewer = chatRoom.currentParticipantOf(query.viewerId());
        ChatParticipant counterpart = chatRoom.counterpartOf(query.viewerId());

        return chatRoomDetailAssembler.assemble(chatRoom, viewer, counterpart);
    }
}
