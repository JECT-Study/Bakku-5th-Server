package com.ject.chat.api.websocket;

import com.ject.chat.api.config.ChatWebSocketConfig;
import com.ject.chat.application.service.AuthenticateChatConnectionHandler;
import com.ject.chat.application.service.AuthorizeChatSubscriptionHandler;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.common.core.exception.CommonErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = ChatWebSocketIntegrationTest.TestApplication.class,
        webEnvironment = WebEnvironment.RANDOM_PORT)
class ChatWebSocketIntegrationTest {

    private static final Long MEMBER_ID = 101L;
    private static final String DESTINATION = "/user/queue/chat-rooms/5";

    @LocalServerPort
    private int port;

    @Autowired
    private AuthenticateChatConnectionHandler authenticateHandler;

    @Autowired
    private AuthorizeChatSubscriptionHandler authorizeHandler;

    @Autowired
    private SimpUserRegistry userRegistry;

    private WebSocketStompClient stompClient;
    private final List<StompSession> sessions = new ArrayList<>();

    @BeforeEach
    void setUp() {
        reset(authenticateHandler, authorizeHandler);
        when(authenticateHandler.authenticate("valid-token")).thenReturn(MEMBER_ID);
        doNothing().when(authorizeHandler).authorize(MEMBER_ID, 5L);
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.start();
    }

    @AfterEach
    void tearDown() {
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
        stompClient.stop();
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-1")
    @Tag("AC:187-chat-stomp-connection:AC-2")
    @Tag("AC:187-chat-stomp-connection:AC-6")
    @Tag("AC:187-chat-stomp-connection:AC-10")
    @DisplayName("실제 STOMP 연결은 인증 회원의 구독과 다중 session 생명주기를 broker registry에 반영한다")
    void connectSubscribeUnsubscribeAndDisconnect_updatesBrokerRegistry() throws Exception {
        StompSession first = connect("valid-token");
        await(() -> sessionCount() == 1);

        StompSession.Subscription subscription = first.subscribe(DESTINATION, discardFrames());

        verify(authenticateHandler).authenticate("valid-token");
        verify(authorizeHandler).authorize(MEMBER_ID, 5L);
        await(() -> subscriptionCount() == 1);

        subscription.unsubscribe();
        await(() -> subscriptionCount() == 0);

        StompSession second = connect("valid-token");
        await(() -> sessionCount() == 2);

        first.disconnect();
        await(() -> sessionCount() == 1);
        assertNotNull(userRegistry.getUser(MEMBER_ID.toString()));

        second.disconnect();
        await(() -> userRegistry.getUser(MEMBER_ID.toString()) == null);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-3")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("인증 실패 CONNECT는 승인 오류의 ERROR frame을 보내고 세션을 등록하지 않는다")
    void connectAuthenticationFailure_returnsErrorWithoutRegisteringSession() throws Exception {
        ErrorFrameHandler missingTokenHandler = new ErrorFrameHandler();
        stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                new StompHeaders(),
                missingTokenHandler);

        assertTrue(missingTokenHandler.await());
        assertEquals("AUTH_001", missingTokenHandler.headers.getFirst("code"));
        assertEquals("401", missingTokenHandler.headers.getFirst("status"));
        assertEquals(0, userRegistry.getUserCount());

        when(authenticateHandler.authenticate("expired-token"))
                .thenThrow(new ChatStompException(CommonErrorCode.TOKEN_EXPIRED));
        ErrorFrameHandler expiredTokenHandler = new ErrorFrameHandler();
        stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders("expired-token"),
                expiredTokenHandler);

        assertTrue(expiredTokenHandler.await());
        assertEquals("AUTH_002", expiredTokenHandler.headers.getFirst("code"));
        assertEquals(0, userRegistry.getUserCount());
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-7")
    @Tag("AC:187-chat-stomp-connection:AC-9")
    @DisplayName("권한 없는 SUBSCRIBE는 CHAT_002 ERROR 뒤 연결을 종료하고 구독을 등록하지 않는다")
    void subscribeAuthorizationFailure_returnsErrorAndClosesSession() throws Exception {
        doThrow(new ChatStompException(ChatErrorCode.NOT_CHAT_PARTICIPANT))
                .when(authorizeHandler).authorize(MEMBER_ID, 5L);
        ErrorFrameHandler handler = new ErrorFrameHandler();
        StompSession session = connect("valid-token", handler);

        session.subscribe(DESTINATION, discardFrames());

        assertTrue(handler.await());
        assertEquals("CHAT_002", handler.headers.getFirst("code"));
        assertEquals("403", handler.headers.getFirst("status"));
        await(() -> !session.isConnected());
        await(() -> userRegistry.getUser(MEMBER_ID.toString()) == null);
    }

    private StompSession connect(String accessToken) throws Exception {
        return connect(accessToken, new StompSessionHandlerAdapter() { });
    }

    private StompSession connect(String accessToken, StompSessionHandlerAdapter handler) throws Exception {
        StompSession session = stompClient.connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        connectHeaders(accessToken),
                        handler)
                .get(3, TimeUnit.SECONDS);
        sessions.add(session);
        return session;
    }

    private static StompHeaders connectHeaders(String accessToken) {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + accessToken);
        return connectHeaders;
    }

    private int sessionCount() {
        SimpUser user = userRegistry.getUser(MEMBER_ID.toString());
        return user == null ? 0 : user.getSessions().size();
    }

    private int subscriptionCount() {
        SimpUser user = userRegistry.getUser(MEMBER_ID.toString());
        if (user == null) {
            return 0;
        }
        return user.getSessions().stream().mapToInt(session -> session.getSubscriptions().size()).sum();
    }

    private static StompFrameHandler discardFrames() {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
            }
        };
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(condition.getAsBoolean());
    }

    private static final class ErrorFrameHandler extends StompSessionHandlerAdapter {
        private final CountDownLatch latch = new CountDownLatch(1);
        private volatile StompHeaders headers;

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            this.headers = headers;
            latch.countDown();
        }

        private boolean await() throws InterruptedException {
            return latch.await(3, TimeUnit.SECONDS);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({ChatWebSocketConfig.class, TestBeans.class})
    static class TestApplication {
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        AuthenticateChatConnectionHandler authenticateChatConnectionHandler() {
            return org.mockito.Mockito.mock(AuthenticateChatConnectionHandler.class);
        }

        @Bean
        AuthorizeChatSubscriptionHandler authorizeChatSubscriptionHandler() {
            return org.mockito.Mockito.mock(AuthorizeChatSubscriptionHandler.class);
        }

        @Bean
        ChatStompAccessInterceptor chatStompAccessInterceptor(
                AuthenticateChatConnectionHandler authenticateHandler,
                AuthorizeChatSubscriptionHandler authorizeHandler) {
            return new ChatStompAccessInterceptor(authenticateHandler, authorizeHandler);
        }

        @Bean
        ChatStompErrorHandler chatStompErrorHandler() {
            return new ChatStompErrorHandler(JsonMapper.builder().build());
        }
    }
}
