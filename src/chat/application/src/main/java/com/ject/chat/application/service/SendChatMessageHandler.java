package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatMessageSendType;
import com.ject.chat.application.dto.ChatPlace;
import com.ject.chat.application.dto.command.SendChatMessageCommand;
import com.ject.chat.application.event.ChatUserMessageCreated;
import com.ject.chat.application.port.ChatMessageImagePort;
import com.ject.chat.application.port.ChatMessageImageRejectedException;
import com.ject.chat.application.port.ChatMessageSaveConflictException;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageRequestFingerprint;
import com.ject.chat.domain.domain.message.ImageContent;
import com.ject.chat.domain.domain.message.PlaceContent;
import com.ject.chat.domain.domain.message.TextContent;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatMessageRepository;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.command.CommandHandler;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@RequiredArgsConstructor
public class SendChatMessageHandler implements CommandHandler<SendChatMessageCommand, Long> {

    private static final Logger log = LoggerFactory.getLogger(SendChatMessageHandler.class);

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatMessageImagePort chatMessageImagePort;
    private final ChatRoomMessageAccessPolicy chatRoomMessageAccessPolicy;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Long handle(SendChatMessageCommand command) {
        if (command.type() != ChatMessageSendType.TEXT && command.type() != ChatMessageSendType.IMAGE
                && command.type() != ChatMessageSendType.PLACE) {
            throw new ChatException(ChatErrorCode.UNSENDABLE_MESSAGE_TYPE);
        }

        ChatRoom room = chatRoomRepository.findByIdForUpdate(command.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        ChatParticipant sender = room.participantHistoryOf(command.senderUserId());
        if (sender.hasLeft()) {
            throw new ChatException(ChatErrorCode.ALREADY_LEFT);
        }

        String incomingFingerprint = fingerprintOfCommand(command);
        Optional<ChatMessage> existing = chatMessageRepository
                .findBySenderUserIdAndClientMessageId(command.senderUserId(), command.clientMessageId());
        if (existing.isPresent()) {
            return matchOrConflict(existing.get(), incomingFingerprint);
        }

        ChatParticipant counterpart = room.counterpartOf(command.senderUserId());
        ChatInputDisabledReason reason = chatRoomMessageAccessPolicy.evaluate(
                command.senderUserId(), counterpart.getMemberId(), counterpart.hasLeft());
        if (reason != null) {
            throw new ChatException(toErrorCode(reason));
        }

        return sendNew(command, room, counterpart, incomingFingerprint);
    }

    /**
     * 신규 전송을 시도한다. 같은 방은 행 잠금으로 직렬화되므로 (senderUserId, clientMessageId) DB 유일성 제약
     * 경합은 항상 다른 방에서 같은 UUID를 재사용한 요청이다. 이미지 확정 이후의 모든 후속 실패에서 이번 호출이
     * 확정한 final key를 한 번만 보상 삭제한다
     */
    private Long sendNew(SendChatMessageCommand command, ChatRoom room, ChatParticipant counterpart,
                          String incomingFingerprint) {
        boolean isImage = command.type() == ChatMessageSendType.IMAGE;
        List<String> finalKeys = isImage ? attachImages(command) : null;
        AtomicBoolean imagesCompensated = new AtomicBoolean(false);
        if (isImage) {
            registerCompensationOnRollback(command.chatRoomId(), finalKeys, imagesCompensated);
        }

        ChatMessage message = createMessage(command, finalKeys, incomingFingerprint);

        ChatMessage saved;
        try {
            saved = chatMessageRepository.save(message);
        } catch (ChatMessageSaveConflictException conflict) {
            // 같은 방은 행 잠금으로 직렬화되므로 이 경합은 다른 방에서 같은 발신자 UUID를 재사용한 요청이다.
            // 현 트랜잭션은 이미 rollback-only일 수 있어 재조회로 성공을 가정하지 않고 바로 CHAT_012로 확정한다
            ChatException clientMessageConflict = new ChatException(ChatErrorCode.CLIENT_MESSAGE_CONFLICT);
            compensateImagesOnce(isImage, command.chatRoomId(), finalKeys, imagesCompensated, clientMessageConflict);
            throw clientMessageConflict;
        } catch (RuntimeException saveFailure) {
            compensateImagesOnce(isImage, command.chatRoomId(), finalKeys, imagesCompensated, saveFailure);
            throw saveFailure;
        }

        try {
            ChatRoom updatedRoom = room.withAdvancedReadPosition(command.senderUserId(), saved.getId());
            chatRoomRepository.save(updatedRoom);
            eventPublisher.publishEvent(new ChatUserMessageCreated(saved.getId(), command.senderUserId()));
            publishIfEnabled(command, counterpart);
            return saved.getId();
        } catch (RuntimeException failure) {
            compensateImagesOnce(isImage, command.chatRoomId(), finalKeys, imagesCompensated, failure);
            throw failure;
        }
    }

    /**
     * TEXT·PLACE는 요청 내용으로 바로 fingerprint를 계산한다. IMAGE는 Handler가 이미 확정한 final key와
     * 호출자가 넘긴 fingerprint(임시 key 기준)를 그대로 쓴다
     */
    private static ChatMessage createMessage(SendChatMessageCommand command, List<String> finalKeys,
                                              String incomingFingerprint) {
        return switch (command.type()) {
            case TEXT -> ChatMessage.createText(command.chatRoomId(), command.senderUserId(),
                    command.clientMessageId(), new TextContent(command.text(), false));
            case IMAGE -> ChatMessage.createImage(command.chatRoomId(), command.senderUserId(),
                    command.clientMessageId(), new ImageContent(finalKeys), incomingFingerprint);
            case PLACE -> ChatMessage.createPlace(command.chatRoomId(), command.senderUserId(),
                    command.clientMessageId(), toPlaceContent(command.place()));
            case SYSTEM, CARD ->
                    throw new IllegalStateException("SYSTEM·CARD는 신규 전송 대상이 아닙니다.");
        };
    }

    private static PlaceContent toPlaceContent(ChatPlace place) {
        return new PlaceContent(place.name(), place.address(), place.latitude(), place.longitude());
    }

    private List<String> attachImages(SendChatMessageCommand command) {
        try {
            return chatMessageImagePort.attachToChat(command.senderUserId(), command.chatRoomId(),
                    command.imageKeys());
        } catch (ChatMessageImageRejectedException rejected) {
            throw new ChatException(ChatErrorCode.INVALID_IMAGE_KEY,
                    rejected.getOrder() + "번째 이미지를 사용할 수 없습니다. key=" + rejected.getKey());
        }
    }

    private void publishIfEnabled(SendChatMessageCommand command, ChatParticipant counterpart) {
        if (!counterpart.isNotificationEnabled()) {
            return;
        }
        eventPublisher.publishEvent(new NotificationRequested(
                NotificationType.CHAT_MESSAGE,
                List.of(counterpart.getMemberId()),
                command.senderUserId(),
                new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, command.chatRoomId()),
                null, null, null));
    }

    private static Long matchOrConflict(ChatMessage existing, String incomingFingerprint) {
        if (fingerprintOfExisting(existing).equals(incomingFingerprint)) {
            return existing.getId();
        }
        throw new ChatException(ChatErrorCode.CLIENT_MESSAGE_CONFLICT);
    }

    /**
     * 트랜잭션이 커밋되지 못하고 끝나면(동기 예외 없이도) 확정 이미지를 보상 삭제하도록 등록한다. 동기 catch
     * 경로와 겹쳐도 guard가 중복 삭제를 막는다
     */
    private void registerCompensationOnRollback(Long chatRoomId, List<String> finalKeys,
                                                  AtomicBoolean compensated) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    compensateImagesOnce(true, chatRoomId, finalKeys, compensated, null);
                }
            }
        });
    }

    /**
     * 이번 호출이 확정한 final key를 한 번만 보상 삭제한다. 동기 실패 경로에서는 삭제 실패를 원래 예외의
     * suppressed로 남긴다. commit 단계 rollback 콜백처럼 붙일 원래 예외가 없으면 조용히 삼키지 않고 ERROR로
     * 남긴다
     */
    private void compensateImagesOnce(boolean isImage, Long chatRoomId, List<String> finalKeys,
                                       AtomicBoolean compensated, RuntimeException originalFailure) {
        if (!isImage || finalKeys == null) {
            return;
        }
        if (!compensated.compareAndSet(false, true)) {
            return;
        }
        try {
            chatMessageImagePort.discardFromChat(chatRoomId, finalKeys);
        } catch (RuntimeException discardFailure) {
            if (originalFailure != null) {
                originalFailure.addSuppressed(discardFailure);
            } else {
                log.error("이미지 보상 삭제 실패. chatRoomId={}, finalKeys={}", chatRoomId, finalKeys, discardFailure);
            }
        }
    }

    private static String fingerprintOfCommand(SendChatMessageCommand command) {
        String payload = switch (command.type()) {
            case TEXT -> command.text();
            case IMAGE -> ChatMessageRequestFingerprint.canonicalizeKeys(command.imageKeys());
            case PLACE -> ChatMessageRequestFingerprint.canonicalizePlace(command.place().name(),
                    command.place().address(), command.place().latitude(), command.place().longitude());
            case SYSTEM, CARD -> throw new IllegalStateException("SYSTEM·CARD는 멱등 비교 대상이 아닙니다.");
        };
        return ChatMessageRequestFingerprint.compute(command.chatRoomId(), command.type().name(), payload);
    }

    private static String fingerprintOfExisting(ChatMessage existing) {
        if (existing.getRequestFingerprint() != null) {
            return existing.getRequestFingerprint();
        }
        String payload = switch (existing.getContent()) {
            case TextContent text -> text.text();
            case ImageContent image -> ChatMessageRequestFingerprint.canonicalizeKeys(image.imageUrls());
            case PlaceContent place -> ChatMessageRequestFingerprint.canonicalizePlace(place.name(),
                    place.address(), place.latitude(), place.longitude());
            default -> throw new IllegalStateException("TEXT·IMAGE·PLACE만 멱등 재요청 대상입니다.");
        };
        return ChatMessageRequestFingerprint.compute(existing.getChatRoomId(), existing.getType().name(), payload);
    }

    private static ChatErrorCode toErrorCode(ChatInputDisabledReason reason) {
        return switch (reason) {
            case BLOCKED -> ChatErrorCode.BLOCKED_USER;
            case COUNTERPART_WITHDRAWN -> ChatErrorCode.COUNTERPART_WITHDRAWN;
            case COUNTERPART_RESTRICTED -> ChatErrorCode.COUNTERPART_RESTRICTED;
            case MEMBER_RESTRICTED -> ChatErrorCode.MEMBER_RESTRICTED;
            case COUNTERPART_LEFT -> ChatErrorCode.COUNTERPART_LEFT;
            case OTHER_EXCHANGE_COMPLETED ->
                    throw new IllegalStateException("전송 접근 정책은 OTHER_EXCHANGE_COMPLETED를 반환하지 않습니다.");
        };
    }
}
