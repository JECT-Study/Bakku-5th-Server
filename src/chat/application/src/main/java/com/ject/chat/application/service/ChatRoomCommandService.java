package com.ject.chat.application.service;

import com.ject.chat.application.command.ChatRoomCommand;
import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomLinkStatus;
import com.ject.chat.application.event.ChatMessageChangeType;
import com.ject.chat.application.event.ChatMessageChanged;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomLockRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ChatRoomCommandService implements ChatRoomCommand {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomLockRepository chatRoomLockRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ChatRoomLink lockAndFind(Long postId, Long requesterId) {
        chatRoomLockRepository.lock(postId, requesterId);
        Optional<ChatRoom> existing = chatRoomRepository.findByPostIdAndRequesterId(postId, requesterId);
        if (existing.isEmpty()) {
            return new ChatRoomLink(null, null, ChatRoomLinkStatus.ABSENT);
        }
        ChatRoom chatRoom = existing.get();
        if (chatRoom.isActiveForRequester()) {
            return new ChatRoomLink(chatRoom.getExchangeId(), chatRoom.getId(), ChatRoomLinkStatus.ACTIVE);
        }
        return new ChatRoomLink(chatRoom.getExchangeId(), null, ChatRoomLinkStatus.LEFT);
    }

    @Override
    @Transactional
    public Long create(Long exchangeId, Long postId, Long requesterId, Long ownerId) {
        ChatRoom chatRoom = ChatRoom.create(exchangeId, postId, requesterId, ownerId);
        ChatRoom savedRoom = chatRoomRepository.save(chatRoom);
        ChatMessage savedCard = saveInitialCard(savedRoom.getId(), exchangeId);
        ChatRoom roomWithReadPosition = savedRoom.withAdvancedReadPosition(requesterId, savedCard.getId());
        chatRoomRepository.save(roomWithReadPosition);
        return savedRoom.getId();
    }

    /**
     * #177 최초 EXCHANGE_ITEMS 카드를 저장한 뒤 같은 chat 트랜잭션에서 {@code ChatMessageChanged(CREATED)}를
     * 발행한다 (#204, R2)
     */
    private ChatMessage saveInitialCard(Long chatRoomId, Long exchangeId) {
        String serverEventKey = "exchange:" + exchangeId + ":room:" + chatRoomId + ":exchange-items-card-created";
        ChatMessage card = ChatMessage.createCard(chatRoomId, new CardContent(CardType.EXCHANGE_ITEMS, exchangeId),
                serverEventKey);
        ChatMessage saved = chatMessageRepository.save(card);
        eventPublisher.publishEvent(new ChatMessageChanged(saved.getId(), ChatMessageChangeType.CREATED));
        return saved;
    }
}
