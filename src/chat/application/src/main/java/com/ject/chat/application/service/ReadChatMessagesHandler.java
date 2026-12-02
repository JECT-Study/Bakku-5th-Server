package com.ject.chat.application.service;

import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.command.CommandHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ReadChatMessagesHandler implements CommandHandler<ReadChatMessagesCommand, ReadMessagesResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;

    @Override
    @Transactional
    public ReadMessagesResult handle(ReadChatMessagesCommand command) {
        ChatRoom room = chatRoomRepository.findByIdForUpdate(command.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        ChatParticipant participant = room.currentParticipantOf(command.memberId());

        if (!chatMessageRepository.existsByIdAndChatRoomId(command.lastReadMessageId(), command.chatRoomId())) {
            throw new ChatException(ChatErrorCode.MESSAGE_NOT_IN_ROOM);
        }

        Long previousLastReadMessageId = participant.getLastReadMessageId();
        Long actualLastReadMessageId = advanceReadPositionIfNeeded(room, participant, command);
        boolean advanced = !Objects.equals(previousLastReadMessageId, actualLastReadMessageId);
        int unreadCount = chatMessageRepository.countUnreadMessages(command.chatRoomId(), command.memberId(),
                actualLastReadMessageId);

        return new ReadMessagesResult(command.chatRoomId(), actualLastReadMessageId, unreadCount, advanced);
    }

    /**
     * 요청값이 현재 읽음 위치보다 클 때만 방을 저장한다. stale 요청은 domain이 기존 참여자를 그대로 돌려주므로
     * 값 비교로 전진 여부를 판정해 불필요한 저장을 막는다
     */
    private Long advanceReadPositionIfNeeded(ChatRoom room, ChatParticipant participant,
                                              ReadChatMessagesCommand command) {
        Long currentLastReadMessageId = participant.getLastReadMessageId();
        ChatRoom advancedRoom = room.withAdvancedReadPosition(command.memberId(), command.lastReadMessageId());
        Long actualLastReadMessageId = advancedRoom.currentParticipantOf(command.memberId()).getLastReadMessageId();

        if (!Objects.equals(currentLastReadMessageId, actualLastReadMessageId)) {
            chatRoomRepository.save(advancedRoom);
        }
        return actualLastReadMessageId;
    }
}
