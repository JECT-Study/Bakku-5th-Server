package com.ject.chat.api.websocket;

import com.ject.chat.application.port.ChatAccessTokenPort;
import com.ject.chat.application.service.AuthenticateChatConnectionHandler;
import com.ject.chat.application.service.AuthorizeChatSubscriptionHandler;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.exception.CommonErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatStompAccessInterceptorTest {

    private static final Long MEMBER_ID = 101L;
    private static final Long ROOM_ID = 5L;
    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");

    private final FakeChatAccessTokenPort tokenPort = new FakeChatAccessTokenPort();
    private final FakeChatRoomRepository roomRepository = new FakeChatRoomRepository();
    private ChatStompAccessInterceptor interceptor;

    @BeforeEach
    void setUp() {
        tokenPort.memberId = MEMBER_ID;
        roomRepository.room = room();
        interceptor = new ChatStompAccessInterceptor(
                new AuthenticateChatConnectionHandler(tokenPort),
                new AuthorizeChatSubscriptionHandler(roomRepository));
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-2")
    @Tag("AC:187-chat-stomp-connection:AC-4")
    @DisplayName("CONNECT는 Bearer 토큰 회원만 Principal로 설정하고 클라이언트 회원 헤더를 무시한다")
    void connect_validBearer_setsAuthenticatedPrincipalOnly() {
        StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
        accessor.setNativeHeader(HttpHeaders.AUTHORIZATION, "bEaReR valid-token");
        accessor.setNativeHeader("memberId", "999");
        accessor.setLogin("attacker");

        Message<?> result = interceptor.preSend(message(accessor), channel());

        ChatMemberPrincipal principal = assertInstanceOf(ChatMemberPrincipal.class,
                StompHeaderAccessor.wrap(result).getUser());
        assertEquals(MEMBER_ID, principal.memberId());
        assertEquals("101", principal.getName());
        assertEquals("valid-token", tokenPort.receivedToken);
        assertEquals(1, tokenPort.invocationCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-3")
    @DisplayName("Authorization 누락·빈 Bearer·다른 scheme은 AUTH_001이다")
    void connect_missingOrNonBearer_throwsAuth001() {
        for (String header : new String[]{null, "Bearer ", "Basic token"}) {
            StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
            if (header != null) {
                accessor.setNativeHeader(HttpHeaders.AUTHORIZATION, header);
            }

            ChatStompException exception = assertThrows(ChatStompException.class,
                    () -> interceptor.preSend(message(accessor), channel()));

            assertEquals(CommonErrorCode.TOKEN_MISSING, exception.getErrorCode());
        }
        assertEquals(0, tokenPort.invocationCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-3")
    @DisplayName("Authorization 값이 여러 개면 AUTH_003이고 인증 Port를 호출하지 않는다")
    void connect_duplicateAuthorization_throwsAuth003() {
        StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
        accessor.addNativeHeader(HttpHeaders.AUTHORIZATION, "Bearer first");
        accessor.addNativeHeader(HttpHeaders.AUTHORIZATION, "Bearer second");

        ChatStompException exception = assertThrows(ChatStompException.class,
                () -> interceptor.preSend(message(accessor), channel()));

        assertEquals(CommonErrorCode.TOKEN_INVALID, exception.getErrorCode());
        assertEquals(0, tokenPort.invocationCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-6")
    @DisplayName("SUBSCRIBE는 Principal 회원과 destination 방 ID로 현재 참여 권한을 확인한다")
    void subscribe_validUserDestination_authorizesParticipant() {
        StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
        accessor.setUser(new ChatMemberPrincipal(MEMBER_ID));
        accessor.setDestination("/user/queue/chat-rooms/5");

        Message<?> original = message(accessor);
        Message<?> result = interceptor.preSend(original, channel());

        assertSame(original, result);
        assertEquals(ROOM_ID, roomRepository.requestedRoomId);
        assertEquals(1, roomRepository.findCount);
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-2")
    @DisplayName("인증 회원은 오류와 사용자 전역 destination을 방 조회 없이 구독한다")
    void subscribe_authenticatedPersonalDestinations_skipRoomAuthorization() {
        for (String destination : new String[]{"/user/queue/chat-errors", "/user/queue/chat-rooms"}) {
            StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
            accessor.setUser(new ChatMemberPrincipal(MEMBER_ID));
            accessor.setDestination(destination);

            Message<?> original = message(accessor);

            assertSame(original, interceptor.preSend(original, channel()));
        }
        assertEquals(0, roomRepository.findCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-8")
    @DisplayName("허용 형식 밖 destination과 0·overflow 방 ID는 COMMON_001이다")
    void subscribe_invalidDestination_throwsCommon001() {
        for (String destination : new String[]{
                "/topic/chat-rooms/5", "/user/queue/chat-rooms/0",
                "/user/queue/chat-rooms/-1", "/user/queue/chat-rooms/9223372036854775808"
        }) {
            StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
            accessor.setUser(new ChatMemberPrincipal(MEMBER_ID));
            accessor.setDestination(destination);

            ChatStompException exception = assertThrows(ChatStompException.class,
                    () -> interceptor.preSend(message(accessor), channel()));

            assertEquals(CommonErrorCode.INVALID_INPUT, exception.getErrorCode());
        }
        assertEquals(0, roomRepository.findCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-3")
    @DisplayName("인증 Principal이 없는 SUBSCRIBE는 AUTH_001이다")
    void subscribe_withoutAuthenticatedPrincipal_throwsAuth001() {
        StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/chat-rooms/5");

        ChatStompException exception = assertThrows(ChatStompException.class,
                () -> interceptor.preSend(message(accessor), channel()));

        assertEquals(CommonErrorCode.TOKEN_MISSING, exception.getErrorCode());
        assertEquals(0, roomRepository.findCount);
    }

    private static StompHeaderAccessor accessor(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("session-1");
        accessor.setLeaveMutable(true);
        return accessor;
    }

    private static Message<byte[]> message(StompHeaderAccessor accessor) {
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static MessageChannel channel() {
        return (message, timeout) -> true;
    }

    private static ChatRoom room() {
        return ChatRoom.of(ROOM_ID, 1L, 10L, MEMBER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, MEMBER_ID, ChatParticipantRole.REQUESTER, null, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, 202L, ChatParticipantRole.OWNER, null, NOW, NOW)), NOW, NOW);
    }

    private static final class FakeChatAccessTokenPort implements ChatAccessTokenPort {
        private Long memberId;
        private String receivedToken;
        private int invocationCount;

        @Override
        public Long authenticate(String accessToken) {
            receivedToken = accessToken;
            invocationCount++;
            return memberId;
        }
    }

    private static final class FakeChatRoomRepository implements ChatRoomRepository {
        private ChatRoom room;
        private Long requestedRoomId;
        private int findCount;

        @Override public ChatRoom save(ChatRoom chatRoom) { throw new AssertionError("구독 권한 검증은 저장하지 않는다"); }
        @Override public Optional<ChatRoom> findById(Long id) {
            requestedRoomId = id;
            findCount++;
            return Optional.ofNullable(room);
        }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.empty(); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }
}
