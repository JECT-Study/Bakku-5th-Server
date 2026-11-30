package com.ject.chat.api.websocket;

import com.ject.chat.application.service.AuthenticateChatConnectionHandler;
import com.ject.chat.application.service.AuthorizeChatSubscriptionHandler;
import com.ject.common.core.exception.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * STOMP CONNECT·SUBSCRIBE의 보안 경계를 판정하는 inbound interceptor (#187)
 */
@Component
@RequiredArgsConstructor
public class ChatStompAccessInterceptor implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";
    private static final Pattern CHAT_ROOM_DESTINATION = Pattern.compile("^/user/queue/chat-rooms/([1-9][0-9]*)$");
    private static final String CHAT_ERRORS_DESTINATION = "/user/queue/chat-errors";
    private static final String CHAT_ROOMS_LIST_DESTINATION = "/user/queue/chat-rooms";

    private final AuthenticateChatConnectionHandler authenticateChatConnectionHandler;
    private final AuthorizeChatSubscriptionHandler authorizeChatSubscriptionHandler;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            return handleConnect(message, accessor);
        }
        if (command == StompCommand.SUBSCRIBE) {
            return handleSubscribe(message, accessor);
        }
        return message;
    }

    private Message<?> handleConnect(Message<?> message, StompHeaderAccessor accessor) {
        String token = bearerTokenOf(accessor.getNativeHeader(HttpHeaders.AUTHORIZATION));
        Long memberId = authenticateChatConnectionHandler.authenticate(token);
        accessor.setUser(new ChatMemberPrincipal(memberId));
        return message;
    }

    private Message<?> handleSubscribe(Message<?> message, StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (!(user instanceof ChatMemberPrincipal principal)) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        String destination = accessor.getDestination();
        if (isPersonalDestination(destination)) {
            return message;
        }
        Long chatRoomId = chatRoomIdOf(destination);
        authorizeChatSubscriptionHandler.authorize(principal.memberId(), chatRoomId);
        return message;
    }

    /**
     * 오류·사용자 전역 destination은 인증 Principal만 있으면 방 조회 없이 구독을 허용한다 (#200, AC-2, D-3)
     */
    private static boolean isPersonalDestination(String destination) {
        return CHAT_ERRORS_DESTINATION.equals(destination) || CHAT_ROOMS_LIST_DESTINATION.equals(destination);
    }

    /**
     * REST와 같이 Bearer scheme 대소문자를 구분하지 않는다. Authorization 값이 없거나 비 Bearer면 AUTH_001,
     * 값이 여러 개면 모호한 입력으로 보고 AUTH_003이다
     */
    private static String bearerTokenOf(List<String> authorizationHeaders) {
        if (authorizationHeaders == null || authorizationHeaders.isEmpty()) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        if (authorizationHeaders.size() > 1) {
            throw new ChatStompException(CommonErrorCode.TOKEN_INVALID);
        }
        String header = authorizationHeaders.get(0);
        if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        String token = header.substring(BEARER.length()).trim();
        if (token.isEmpty()) {
            throw new ChatStompException(CommonErrorCode.TOKEN_MISSING);
        }
        return token;
    }

    /**
     * 양의 정수 채팅방 ID를 가진 정확한 destination 형식만 허용한다. 형식 밖·overflow는 COMMON_001이다
     */
    private static Long chatRoomIdOf(String destination) {
        if (destination == null) {
            throw new ChatStompException(CommonErrorCode.INVALID_INPUT);
        }
        Matcher matcher = CHAT_ROOM_DESTINATION.matcher(destination);
        if (!matcher.matches()) {
            throw new ChatStompException(CommonErrorCode.INVALID_INPUT);
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException e) {
            throw new ChatStompException(CommonErrorCode.INVALID_INPUT);
        }
    }
}
