package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.port.ChatMessageSaveConflictException;
import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageType;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.infrastructure.entity.ChatMessageEntity;
import com.ject.chat.infrastructure.entity.ChatMessageImageEntity;
import com.ject.chat.infrastructure.jpa.ChatMessageEntityRepository;
import com.ject.chat.infrastructure.jpa.ChatMessageImageEntityRepository;
import com.ject.chat.infrastructure.mapper.ChatMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class JpaChatMessageRepository implements ChatMessageRepository {

    private static final String SENDER_CLIENT_MESSAGE_UNIQUE_CONSTRAINT = "uq_chat_message_sender_client_message";

    private final ChatMessageEntityRepository chatMessageEntityRepository;
    private final ChatMessageImageEntityRepository chatMessageImageEntityRepository;

    @Override
    @Transactional
    public ChatMessage save(ChatMessage chatMessage) {
        ChatMessageEntity savedMessage;
        try {
            savedMessage = chatMessageEntityRepository.save(ChatMessageMapper.toEntity(chatMessage));
        } catch (DataIntegrityViolationException e) {
            if (isSenderClientMessageConflict(e)) {
                throw new ChatMessageSaveConflictException(chatMessage.getSenderUserId(),
                        chatMessage.getClientMessageId(), e);
            }
            throw e;
        }
        List<ChatMessageImageEntity> images = ChatMessageMapper.toImageEntities(savedMessage, chatMessage);
        if (!images.isEmpty()) {
            chatMessageImageEntityRepository.saveAll(images);
        }
        return toDomain(savedMessage);
    }

    /**
     * (sender_user_id, client_message_id) 유일성 제약 위반만 경합으로 구분한다. 다른 DB 제약 위반은 그대로
     * 전파해 혼동하지 않는다
     */
    private static boolean isSenderClientMessageConflict(DataIntegrityViolationException e) {
        Throwable cause = e.getMostSpecificCause();
        return cause != null && String.valueOf(cause.getMessage()).contains(SENDER_CLIENT_MESSAGE_UNIQUE_CONSTRAINT);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChatMessage> findById(Long id) {
        return chatMessageEntityRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId) {
        return chatMessageEntityRepository.findBySenderUserIdAndClientMessageId(senderUserId, clientMessageId)
                .map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit) {
        Long before = beforeMessageId == null ? Long.MAX_VALUE : beforeMessageId;
        List<ChatMessageEntity> entities = chatMessageEntityRepository.findRecent(chatRoomId, before,
                Limit.of(limit));
        return toDomain(entities);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId) {
        List<ChatMessageEntity> entities =
                chatMessageEntityRepository.findByChatRoomIdAndIdGreaterThanOrderByIdAsc(chatRoomId, afterMessageId);
        return toDomain(entities);
    }

    @Override
    public boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId) {
        return chatMessageEntityRepository.existsByIdAndChatRoomId(messageId, chatRoomId);
    }

    @Override
    @Transactional(readOnly = true)
    public int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId) {
        Long normalizedLastReadMessageId = lastReadMessageId == null ? 0L : lastReadMessageId;
        return Math.toIntExact(
                chatMessageEntityRepository.countUnreadMessages(chatRoomId, memberId, normalizedLastReadMessageId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChatMessage> findByServerEventKey(String serverEventKey) {
        return chatMessageEntityRepository.findByServerEventKey(serverEventKey).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChatMessage> findCard(Long chatRoomId, CardType cardType, Long targetId) {
        return chatMessageEntityRepository.findByChatRoomIdAndCardTypeAndCardTargetId(chatRoomId, cardType, targetId)
                .map(this::toDomain);
    }

    private ChatMessage toDomain(ChatMessageEntity entity) {
        List<ChatMessageImageEntity> images = entity.getType() == ChatMessageType.IMAGE
                ? chatMessageImageEntityRepository.findByMessageIdInOrderByMessageIdAscSortOrderAsc(
                        List.of(entity.getId()))
                : List.of();
        return ChatMessageMapper.toDomain(entity, images);
    }

    private List<ChatMessage> toDomain(List<ChatMessageEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }
        List<Long> messageIds = entities.stream().map(ChatMessageEntity::getId).toList();
        Map<Long, List<ChatMessageImageEntity>> imagesByMessageId =
                chatMessageImageEntityRepository.findByMessageIdInOrderByMessageIdAscSortOrderAsc(messageIds).stream()
                        .collect(Collectors.groupingBy(image -> image.getMessage().getId()));
        return entities.stream()
                .map(entity -> ChatMessageMapper.toDomain(entity,
                        imagesByMessageId.getOrDefault(entity.getId(), List.of())))
                .toList();
    }
}
