package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatReadPositionData;
import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.event.ChatTotalUnreadCountData;
import com.ject.chat.api.dto.event.ChatUserEvent;
import com.ject.chat.api.dto.event.ChatUserEventType;
import com.ject.chat.api.dto.request.ChatReadStompRequest;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.application.dto.ChatReadDeliveryResult;
import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.query.GetChatReadDeliveryQuery;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.web.image.ImageUrlResolver;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * STOMP {@code SEND /app/chat-rooms/{chatRoomId}/read} 진입점과 SEND 전용 오류 처리 (#202). 메시지
 * 전송 Controller와 책임을 분리한다
 */
@Controller
@RequiredArgsConstructor
public class ChatReadStompController {

    private static final Logger log = LoggerFactory.getLogger(ChatReadStompController.class);
    private static final String CHAT_ERRORS_DESTINATION = "/queue/chat-errors";
    private static final String USER_CHAT_ROOMS_DESTINATION = "/queue/chat-rooms";

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final SimpMessagingTemplate messagingTemplate;
    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final ChatCommandErrorResponseFactory chatCommandErrorResponseFactory;
    private final ImageUrlResolver imageUrlResolver;

    @MessageMapping("/chat-rooms/{chatRoomId}/read")
    public void readMessages(@DestinationVariable("chatRoomId") Long chatRoomId,
                              @Valid ChatReadStompRequest request,
                              Principal principal) {
        validateChatRoomId(chatRoomId);
        Long readerMemberId = requireReader(principal).memberId();

        ReadMessagesResult result = commandBus.send(request.toCommand(chatRoomId, readerMemberId));
        if (!result.advanced()) {
            return;
        }

        ChatReadDeliveryResult delivery = queryBus.send(
                GetChatReadDeliveryQuery.builder().chatRoomId(chatRoomId).readerMemberId(readerMemberId).build());
        publishReadPositionUpdated(chatRoomId, readerMemberId, result.lastReadMessageId(), delivery);
        publishRoomSummaryUpdated(chatRoomId, readerMemberId, delivery);
        publishTotalUnreadCountUpdated(chatRoomId, readerMemberId, delivery);
    }

    @MessageExceptionHandler
    public void handleReadError(Message<?> message, Principal principal, Exception exception) {
        if (!(principal instanceof ChatMemberPrincipal reader)) {
            log.warn("읽음 처리 Principal 없이 SEND 처리 중 오류가 발생해 개인 오류를 전달할 수 없다");
            return;
        }
        ChatCommandErrorResponse errorResponse = chatCommandErrorResponseFactory.from(message, exception);
        messagingTemplate.convertAndSendToUser(reader.memberId().toString(), CHAT_ERRORS_DESTINATION, errorResponse);
    }

    private void publishReadPositionUpdated(Long chatRoomId, Long readerMemberId, Long actualLastReadMessageId,
                                             ChatReadDeliveryResult delivery) {
        ChatReadPositionData data = new ChatReadPositionData(readerMemberId, actualLastReadMessageId);
        ChatRoomEvent<ChatReadPositionData> event = new ChatRoomEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatRoomEventType.READ_POSITION_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                data);
        String destination = "/queue/chat-rooms/" + chatRoomId;
        for (Long recipientMemberId : delivery.recipientMemberIds()) {
            messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), destination, event);
        }
    }

    private void publishRoomSummaryUpdated(Long chatRoomId, Long readerMemberId, ChatReadDeliveryResult delivery) {
        ChatUserEvent<ChatRoomSummaryResponse> event = new ChatUserEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatUserEventType.ROOM_SUMMARY_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                ChatRoomSummaryResponse.from(delivery.roomSummary(), imageUrlResolver));
        messagingTemplate.convertAndSendToUser(readerMemberId.toString(), USER_CHAT_ROOMS_DESTINATION, event);
    }

    private void publishTotalUnreadCountUpdated(Long chatRoomId, Long readerMemberId,
                                                  ChatReadDeliveryResult delivery) {
        ChatUserEvent<ChatTotalUnreadCountData> event = new ChatUserEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                new ChatTotalUnreadCountData(delivery.totalUnreadCount()));
        messagingTemplate.convertAndSendToUser(readerMemberId.toString(), USER_CHAT_ROOMS_DESTINATION, event);
    }

    private static ChatMemberPrincipal requireReader(Principal principal) {
        if (!(principal instanceof ChatMemberPrincipal reader)) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        return reader;
    }

    /**
     * destination의 chatRoomId는 양의 정수만 허용한다 (AC-1). overflow·숫자가 아닌 값은 DestinationVariable
     * 변환 단계에서 이미 argument resolution 오류로 걸러진다
     */
    private static void validateChatRoomId(Long chatRoomId) {
        if (chatRoomId == null || chatRoomId <= 0) {
            throw new ChatStompException(CommonErrorCode.INVALID_INPUT);
        }
    }
}
