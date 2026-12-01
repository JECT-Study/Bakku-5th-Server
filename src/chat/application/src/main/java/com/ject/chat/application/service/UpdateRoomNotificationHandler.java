package com.ject.chat.application.service;

import com.ject.chat.application.dto.command.UpdateRoomNotificationCommand;
import com.ject.chat.application.event.ChatRoomNotificationChanged;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.command.CommandHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateRoomNotificationHandler implements CommandHandler<UpdateRoomNotificationCommand, Long> {

    private final ChatRoomRepository chatRoomRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Long handle(UpdateRoomNotificationCommand command) {
        ChatRoom room = chatRoomRepository.findByIdForUpdate(command.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));

        ChatRoom updated = room.withParticipantNotification(command.memberId(), command.enabled());
        if (updated != room) {
            chatRoomRepository.save(updated);
            eventPublisher.publishEvent(new ChatRoomNotificationChanged(command.chatRoomId(), command.memberId()));
        }
        return command.chatRoomId();
    }
}
