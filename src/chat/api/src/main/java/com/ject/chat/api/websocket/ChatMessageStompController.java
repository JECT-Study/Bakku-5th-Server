package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.request.ChatMessageStompRequest;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.query.GetChatMessageDeliveryQuery;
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
 * STOMP {@code SEND /app/chat-rooms/{chatRoomId}/messages} 진입점과 SEND 전용 오류 처리 (#198, #200)
 */
@Controller
@RequiredArgsConstructor
public class ChatMessageStompController {

    private static final Logger log = LoggerFactory.getLogger(ChatMessageStompController.class);
    private static final String CHAT_ERRORS_DESTINATION = "/queue/chat-errors";

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final SimpMessagingTemplate messagingTemplate;
    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final ChatCommandErrorResponseFactory chatCommandErrorResponseFactory;
    private final ImageUrlResolver imageUrlResolver;

    @MessageMapping("/chat-rooms/{chatRoomId}/messages")
    public void sendMessage(@DestinationVariable("chatRoomId") Long chatRoomId,
                             @Valid ChatMessageStompRequest request,
                             Principal principal) {
        validateChatRoomId(chatRoomId);
        Long senderMemberId = requireSender(principal).memberId();

        Long messageId = commandBus.send(request.toCommand(chatRoomId, senderMemberId));
        ChatMessageDeliveryResult delivery = queryBus.send(
                GetChatMessageDeliveryQuery.builder().messageId(messageId).senderUserId(senderMemberId).build());
        publishMessageCreated(chatRoomId, delivery);
    }

    @MessageExceptionHandler
    public void handleSendError(Message<?> message, Principal principal, Exception exception) {
        if (!(principal instanceof ChatMemberPrincipal sender)) {
            log.warn("발신자 Principal 없이 SEND 처리 중 오류가 발생해 개인 오류를 전달할 수 없다");
            return;
        }
        ChatCommandErrorResponse errorResponse = chatCommandErrorResponseFactory.from(message, exception);
        messagingTemplate.convertAndSendToUser(sender.memberId().toString(), CHAT_ERRORS_DESTINATION, errorResponse);
    }

    private void publishMessageCreated(Long chatRoomId, ChatMessageDeliveryResult delivery) {
        MessageResponse data = MessageResponse.from(delivery.message(), imageUrlResolver);
        ChatRoomEvent<MessageResponse> event = new ChatRoomEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatRoomEventType.MESSAGE_CREATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                data);
        String destination = "/queue/chat-rooms/" + chatRoomId;
        for (Long recipientMemberId : delivery.recipientMemberIds()) {
            messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), destination, event);
        }
    }

    private static ChatMemberPrincipal requireSender(Principal principal) {
        if (!(principal instanceof ChatMemberPrincipal sender)) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        return sender;
    }

    /**
     * destination의 chatRoomId는 양의 정수만 허용한다 (AC-3). overflow·숫자가 아닌 값은 DestinationVariable
     * 변환 단계에서 이미 argument resolution 오류로 걸러진다
     */
    private static void validateChatRoomId(Long chatRoomId) {
        if (chatRoomId == null || chatRoomId <= 0) {
            throw new ChatStompException(CommonErrorCode.INVALID_INPUT);
        }
    }
}
