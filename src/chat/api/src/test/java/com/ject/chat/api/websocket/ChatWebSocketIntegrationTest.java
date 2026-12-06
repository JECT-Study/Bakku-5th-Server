package com.ject.chat.api.websocket;

import com.ject.chat.api.config.ChatWebSocketConfig;
import com.ject.chat.api.dto.event.ChatRoomEvent;
import com.ject.chat.api.dto.event.ChatRoomEventType;
import com.ject.chat.api.dto.event.ChatUserEvent;
import com.ject.chat.api.dto.event.ChatUserEventType;
import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.request.ChatMessageStompRequest;
import com.ject.chat.api.dto.request.ChatReadStompRequest;
import com.ject.chat.application.dto.ChatMessageDeliveryResult;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatReadDeliveryResult;
import com.ject.chat.application.dto.ChatRoomCounterpartSummary;
import com.ject.chat.application.dto.ChatRoomLastMessage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.chat.application.dto.ChatRoomPostSummary;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.ChatRoomRealtimeDeliveryResult;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatMemberUsageStatus;
import com.ject.chat.application.dto.ChatNoShowSummary;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;
import com.ject.chat.application.dto.CounterpartDetail;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.TextMessageContentResult;
import com.ject.chat.application.dto.query.GetChatRoomRealtimeDeliveryQuery;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.dto.query.GetChatTotalUnreadCountQuery;
import com.ject.chat.application.dto.query.GetChatMessageDeliveryQuery;
import com.ject.chat.application.dto.query.GetChatReadDeliveryQuery;
import com.ject.chat.application.dto.query.GetServerChatMessageDeliveryQuery;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import com.ject.chat.application.event.ChatUserMessageCreated;
import com.ject.chat.application.event.ChatRoomNotificationChanged;
import com.ject.chat.application.event.ChatRoomParticipantLeft;
import com.ject.chat.application.service.AuthenticateChatConnectionHandler;
import com.ject.chat.application.service.AuthorizeChatSubscriptionHandler;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.image.ImageUrlResolver;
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
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = ChatWebSocketIntegrationTest.TestApplication.class,
        webEnvironment = WebEnvironment.RANDOM_PORT)
class ChatWebSocketIntegrationTest {

    private static final Long MEMBER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final String DESTINATION = "/user/queue/chat-rooms/5";
    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @LocalServerPort
    private int port;

    @Autowired
    private AuthenticateChatConnectionHandler authenticateHandler;

    @Autowired
    private AuthorizeChatSubscriptionHandler authorizeHandler;

    @Autowired
    private CommandBus commandBus;

    @Autowired
    private QueryBus queryBus;

    @Autowired
    private SimpUserRegistry userRegistry;

    @Autowired
    private ChatRoomStateEventListener roomStateEventListener;

    @Autowired
    private ApplicationContext applicationContext;

    private WebSocketStompClient stompClient;
    private final List<StompSession> sessions = new ArrayList<>();
    private final List<TrackedSubscription> subscriptions = new ArrayList<>();
    private final List<WebSocketStompClient> additionalStompClients = new ArrayList<>();
    private final List<ThreadPoolTaskScheduler> clientHeartbeatSchedulers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        reset(authenticateHandler, authorizeHandler, commandBus, queryBus);
        when(authenticateHandler.authenticate("valid-token")).thenReturn(MEMBER_ID);
        doNothing().when(authorizeHandler).authorize(MEMBER_ID, 5L);
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter(JsonMapper.builder().build()));
        stompClient.setTaskScheduler(createClientHeartbeatScheduler());
        stompClient.setDefaultHeartbeat(new long[]{10_000L, 10_000L});
        stompClient.setReceiptTimeLimit(ASYNC_TIMEOUT.toMillis());
        stompClient.start();
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        for (TrackedSubscription trackedSubscription : List.copyOf(subscriptions)) {
            if (trackedSubscription.session().isConnected()) {
                unsubscribeAndAwait(trackedSubscription.subscription());
            }
        }
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
        await("테스트 종료 후 STOMP session 정리", () -> userRegistry.getUserCount() == 0);
        additionalStompClients.forEach(WebSocketStompClient::stop);
        stompClient.stop();
        clientHeartbeatSchedulers.forEach(ThreadPoolTaskScheduler::shutdown);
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

        StompSession.Subscription subscription = subscribeAndAwait(first, DESTINATION, discardFrames());

        verify(authenticateHandler).authenticate("valid-token");
        await(() -> subscriptionCount() == 1);
        verify(authorizeHandler).authorize(MEMBER_ID, 5L);

        unsubscribeAndAwait(subscription);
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
    @DisplayName("STOMP 연결은 양방향 10초 heartbeat를 협상하고 전용 scheduler로 유휴 연결을 유지한다")
    void connect_negotiatesHeartbeatAndUsesManagedScheduler() throws Exception {
        HeartbeatSessionHandler handler = new HeartbeatSessionHandler();

        StompSession session = connect("valid-token", handler);

        assertArrayEquals(new long[]{10_000L, 10_000L}, handler.connectedHeaders.getHeartbeat());
        assertTrue(session.isConnected());
        ThreadPoolTaskScheduler scheduler = applicationContext.getBean(
                "chatWebSocketHeartbeatTaskScheduler", ThreadPoolTaskScheduler.class);
        assertEquals(1, scheduler.getPoolSize());
        assertEquals("chat-websocket-heartbeat-", scheduler.getThreadNamePrefix());
        assertTrue(scheduler.isRemoveOnCancelPolicy());
    }

    @Test
    @DisplayName("한 session의 client heartbeat가 중단되면 해당 session만 정리하고 다른 연결은 유지한다")
    void missingClientHeartbeat_closesOnlyTimedOutSession() throws Exception {
        StompSession activeSession = connect("valid-token");
        ThreadPoolTaskScheduler silentScheduler = createClientHeartbeatScheduler();
        WebSocketStompClient silentClient = createStompClient(silentScheduler);
        StompSession silentSession = silentClient.connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        connectHeaders("valid-token"),
                        new StompSessionHandlerAdapter() { })
                .get(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        sessions.add(silentSession);
        await(() -> sessionCount() == 2);

        silentScheduler.shutdown();

        await(Duration.ofSeconds(45), () -> sessionCount() == 1);
        assertTrue(activeSession.isConnected());
        assertTrue(!silentSession.isConnected());
        assertNotNull(userRegistry.getUser(MEMBER_ID.toString()));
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

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-1")
    @Tag("AC:200-chat-message-send:AC-6")
    @DisplayName("실제 STOMP SEND 성공은 개인 채팅방 destination으로 MESSAGE_CREATED를 전달한다")
    void sendMessage_success_deliversMessageCreatedFrame() throws Exception {
        when(commandBus.send(any())).thenReturn(501L);
        when(queryBus.send(any())).thenReturn(delivery());
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatRoomEvent> handler = new CapturingFrameHandler<>(ChatRoomEvent.class);
        subscribeAndAwait(session, DESTINATION, handler);

        session.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(handler.await());
        ChatRoomEvent<?> event = handler.payload;
        assertEquals("MESSAGE_CREATED", event.type().name());
        assertEquals(5L, event.chatRoomId());
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-9")
    @DisplayName("실제 STOMP SEND 도메인 실패는 개인 오류 frame을 보내고 연결을 유지한다")
    void sendMessage_domainFailure_deliversErrorWithoutDisconnect() throws Exception {
        when(commandBus.send(any())).thenThrow(new ChatException(ChatErrorCode.COUNTERPART_LEFT));
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatCommandErrorResponse> handler =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        subscribeAndAwait(session, "/user/queue/chat-errors", handler);

        session.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(handler.await());
        assertEquals("CHAT_004", handler.payload.code());
        assertTrue(session.isConnected());
    }

    @Test
    @Tag("202-chat-read-realtime-sync")
    @Tag("AC:202-chat-read-realtime-sync:AC-2")
    @Tag("AC:202-chat-read-realtime-sync:AC-3")
    @Tag("AC:202-chat-read-realtime-sync:AC-5")
    @DisplayName("실제 읽음 SEND는 양 참여자 방 큐와 읽은 회원 전역 큐에만 이벤트를 전달한다")
    void readMessages_advanced_deliversRoomEventsAndReaderGlobalEvents() throws Exception {
        when(authenticateHandler.authenticate("reader-token")).thenReturn(MEMBER_ID);
        when(authenticateHandler.authenticate("counterpart-token")).thenReturn(COUNTERPART_ID);
        doNothing().when(authorizeHandler).authorize(COUNTERPART_ID, 5L);
        when(commandBus.send(any())).thenReturn(new ReadMessagesResult(5L, 121L, 0, true));
        when(queryBus.send(any())).thenReturn(readDelivery());

        StompSession readerSession = connect("reader-token");
        StompSession counterpartSession = connect("counterpart-token");
        CapturingFrameHandler<ChatRoomEvent> readerRoom = new CapturingFrameHandler<>(ChatRoomEvent.class);
        CapturingFrameHandler<ChatRoomEvent> counterpartRoom = new CapturingFrameHandler<>(ChatRoomEvent.class);
        CountingFrameHandler<ChatUserEvent> readerGlobal = new CountingFrameHandler<>(ChatUserEvent.class, 2);
        CapturingFrameHandler<ChatUserEvent> counterpartGlobal = new CapturingFrameHandler<>(ChatUserEvent.class);
        subscribeAndAwait(readerSession, DESTINATION, readerRoom);
        subscribeAndAwait(counterpartSession, DESTINATION, counterpartRoom);
        subscribeAndAwait(readerSession, "/user/queue/chat-rooms", readerGlobal);
        subscribeAndAwait(counterpartSession, "/user/queue/chat-rooms", counterpartGlobal);

        readerSession.send("/app/chat-rooms/5/read", readRequestPayload());

        assertTrue(readerRoom.await());
        assertTrue(counterpartRoom.await());
        assertTrue(readerGlobal.await());
        assertEquals("READ_POSITION_UPDATED", readerRoom.payload.type().name());
        assertEquals("READ_POSITION_UPDATED", counterpartRoom.payload.type().name());
        assertEquals(2, readerGlobal.payloads.size());
        assertTrue(counterpartGlobal.receivesNothingFor(300));
    }

    @Test
    @Tag("202-chat-read-realtime-sync")
    @Tag("AC:202-chat-read-realtime-sync:AC-6")
    @DisplayName("실제 동일·stale 읽음 SEND는 후속 조회와 이벤트를 만들지 않는다")
    void readMessages_notAdvanced_deliversNoEvent() throws Exception {
        when(commandBus.send(any())).thenReturn(new ReadMessagesResult(5L, 130L, 0, false));
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatRoomEvent> roomHandler = new CapturingFrameHandler<>(ChatRoomEvent.class);
        CapturingFrameHandler<ChatUserEvent> globalHandler = new CapturingFrameHandler<>(ChatUserEvent.class);
        subscribeAndAwait(session, DESTINATION, roomHandler);
        subscribeAndAwait(session, "/user/queue/chat-rooms", globalHandler);

        session.send("/app/chat-rooms/5/read", readRequestPayload());

        assertTrue(roomHandler.receivesNothingFor(300));
        assertTrue(globalHandler.receivesNothingFor(300));
        verifyNoInteractions(queryBus);
        assertTrue(session.isConnected());
    }

    @Test
    @Tag("202-chat-read-realtime-sync")
    @Tag("AC:202-chat-read-realtime-sync:AC-7")
    @DisplayName("실제 읽음 SEND 도메인 실패는 개인 오류를 보내고 연결을 유지한다")
    void readMessages_domainFailure_deliversErrorWithoutDisconnect() throws Exception {
        when(commandBus.send(any())).thenThrow(new ChatException(ChatErrorCode.MESSAGE_NOT_IN_ROOM));
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatCommandErrorResponse> handler =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        subscribeAndAwait(session, "/user/queue/chat-errors", handler);

        session.send("/app/chat-rooms/5/read", readRequestPayload());

        assertTrue(handler.await());
        assertEquals("CHAT_007", handler.payload.code());
        assertEquals("/app/chat-rooms/5/read", handler.payload.destination());
        assertTrue(session.isConnected());
    }

    @Test
    @DisplayName("SEND 업무 오류는 발신 회원에게만 전달되고 다른 회원 연결에는 노출되지 않는다")
    void sendMessage_domainFailure_isolatedFromOtherMember() throws Exception {
        when(authenticateHandler.authenticate("sender-token")).thenReturn(MEMBER_ID);
        when(authenticateHandler.authenticate("other-token")).thenReturn(COUNTERPART_ID);
        when(commandBus.send(any())).thenThrow(new ChatException(ChatErrorCode.COUNTERPART_LEFT));
        StompSession senderSession = connect("sender-token");
        StompSession otherSession = connect("other-token");
        CapturingFrameHandler<ChatCommandErrorResponse> senderErrors =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        CapturingFrameHandler<ChatCommandErrorResponse> otherErrors =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        subscribeAndAwait(senderSession, "/user/queue/chat-errors", senderErrors);
        subscribeAndAwait(otherSession, "/user/queue/chat-errors", otherErrors);

        senderSession.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(senderErrors.await());
        assertEquals("CHAT_004", senderErrors.payload.code());
        assertTrue(otherErrors.receivesNothingFor(300));
        assertTrue(senderSession.isConnected());
        assertTrue(otherSession.isConnected());
    }

    @Test
    @DisplayName("실제 STOMP Bean Validation 실패는 field errors를 가진 COMMON_001이고 연결을 유지한다")
    void sendMessage_validationFailure_deliversCommon001WithFieldErrors() throws Exception {
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatCommandErrorResponse> errors =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        subscribeAndAwait(session, "/user/queue/chat-errors", errors);
        ChatMessageStompRequest invalidRequest = new ChatMessageStompRequest(
                "01933f5e-7b2a-7000-8000-000000000001",
                "01933f5e-7b2a-7000-8000-000000000002",
                MessageType.TEXT,
                "",
                null,
                null);

        session.send("/app/chat-rooms/5/messages", invalidRequest);

        assertTrue(errors.await());
        assertEquals("COMMON_001", errors.payload.code());
        assertTrue(errors.payload.errors().stream().anyMatch(error -> "text".equals(error.field())));
        assertTrue(session.isConnected());
        verifyNoInteractions(commandBus, queryBus);
    }

    @Test
    @DisplayName("같은 회원의 활성 세션들은 개인 오류를 각각 받고 한 세션 종료가 나머지를 끊지 않는다")
    void sendMessage_domainFailure_fansOutToMemberSessions() throws Exception {
        when(commandBus.send(any())).thenThrow(new ChatException(ChatErrorCode.COUNTERPART_LEFT));
        StompSession firstSession = connect("valid-token");
        StompSession secondSession = connect("valid-token");
        CapturingFrameHandler<ChatCommandErrorResponse> firstErrors =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        CapturingFrameHandler<ChatCommandErrorResponse> secondErrors =
                new CapturingFrameHandler<>(ChatCommandErrorResponse.class);
        subscribeAndAwait(firstSession, "/user/queue/chat-errors", firstErrors);
        subscribeAndAwait(secondSession, "/user/queue/chat-errors", secondErrors);

        firstSession.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(firstErrors.await());
        assertTrue(secondErrors.await());
        firstSession.disconnect();
        await(() -> sessionCount() == 1);
        assertTrue(secondSession.isConnected());
    }

    @Test
    @DisplayName("연결 종료 뒤 새 세션은 CONNECT 인증과 방 구독 권한을 다시 확인하고 최신 이벤트를 받는다")
    void reconnect_reauthenticatesAndResubscribes() throws Exception {
        when(commandBus.send(any())).thenReturn(501L);
        when(queryBus.send(any())).thenReturn(delivery());
        StompSession disconnectedSession = connect("valid-token");
        subscribeAndAwait(disconnectedSession, DESTINATION, discardFrames());

        disconnectedSession.disconnect();
        await(() -> userRegistry.getUser(MEMBER_ID.toString()) == null);

        StompSession reconnectedSession = connect("valid-token");
        CapturingFrameHandler<ChatRoomEvent> roomEvents = new CapturingFrameHandler<>(ChatRoomEvent.class);
        subscribeAndAwait(reconnectedSession, DESTINATION, roomEvents);
        reconnectedSession.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(roomEvents.await());
        assertEquals(ChatRoomEventType.MESSAGE_CREATED, roomEvents.payload.type());
        verify(authenticateHandler, times(2)).authenticate("valid-token");
        verify(authorizeHandler, times(2)).authorize(MEMBER_ID, 5L);
    }

    @Test
    @DisplayName("한 세션의 중복 구독은 delivery를 늘릴 수 있어도 SEND 명령은 한 번만 처리한다")
    void duplicateSubscriptions_processSendCommandOnce() throws Exception {
        when(commandBus.send(any())).thenReturn(501L);
        when(queryBus.send(any())).thenReturn(delivery());
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatRoomEvent> firstSubscription =
                new CapturingFrameHandler<>(ChatRoomEvent.class);
        CapturingFrameHandler<ChatRoomEvent> secondSubscription =
                new CapturingFrameHandler<>(ChatRoomEvent.class);
        subscribeAndAwait(session, DESTINATION, firstSubscription);
        subscribeAndAwait(session, DESTINATION, secondSubscription);

        session.send("/app/chat-rooms/5/messages", requestPayload());

        assertTrue(firstSubscription.await());
        assertTrue(secondSubscription.await());
        verify(commandBus, times(1)).send(any());
        verify(queryBus, times(1)).send(any());
    }

    @Test
    @DisplayName("실제 STOMP 연결부터 메시지 전송·읽음·방 상태 갱신까지 양 회원 이벤트가 이어진다")
    void connectSubscribeSendReadAndStateUpdate_deliversIntegratedFlow() throws Exception {
        when(authenticateHandler.authenticate("sender-token")).thenReturn(MEMBER_ID);
        when(authenticateHandler.authenticate("reader-token")).thenReturn(COUNTERPART_ID);
        doNothing().when(authorizeHandler).authorize(COUNTERPART_ID, 5L);
        when(commandBus.send(any())).thenAnswer(invocation -> invocation.getArgument(0) instanceof ReadChatMessagesCommand
                ? new ReadMessagesResult(5L, 501L, 0, true)
                : 501L);
        when(queryBus.send(any())).thenAnswer(invocation -> {
            Object query = invocation.getArgument(0);
            if (query instanceof GetChatMessageDeliveryQuery) return stateDelivery();
            if (query instanceof GetChatReadDeliveryQuery) return readDelivery();
            if (query instanceof GetChatRoomDetailQuery) return detail(false);
            if (query instanceof GetChatRoomRealtimeDeliveryQuery) {
                return new ChatRoomRealtimeDeliveryResult(summary(COUNTERPART_ID), 0);
            }
            throw new AssertionError("예상하지 못한 query: " + query);
        });
        StompSession senderSession = connect("sender-token");
        StompSession readerSession = connect("reader-token");
        CountingFrameHandler<ChatRoomEvent> senderRoomEvents =
                new CountingFrameHandler<>(ChatRoomEvent.class, 2);
        CountingFrameHandler<ChatRoomEvent> readerRoomEvents =
                new CountingFrameHandler<>(ChatRoomEvent.class, 3);
        CountingFrameHandler<ChatUserEvent> readerGlobalEvents =
                new CountingFrameHandler<>(ChatUserEvent.class, 3);
        subscribeAndAwait(senderSession, DESTINATION, senderRoomEvents);
        subscribeAndAwait(readerSession, DESTINATION, readerRoomEvents);
        subscribeAndAwait(readerSession, "/user/queue/chat-rooms", readerGlobalEvents);

        senderSession.send("/app/chat-rooms/5/messages", requestPayload());
        readerSession.send("/app/chat-rooms/5/read",
                new ChatReadStompRequest("01933f5e-7b2a-7000-8000-000000000003", 501L));
        roomStateEventListener.handle(new ChatRoomNotificationChanged(5L, COUNTERPART_ID));

        assertTrue(senderRoomEvents.await());
        assertTrue(readerRoomEvents.await());
        assertTrue(readerGlobalEvents.await());
        assertTrue(senderRoomEvents.payloads.stream().map(ChatRoomEvent::type).toList()
                .containsAll(List.of(ChatRoomEventType.MESSAGE_CREATED, ChatRoomEventType.READ_POSITION_UPDATED)));
        assertTrue(readerRoomEvents.payloads.stream().map(ChatRoomEvent::type).toList()
                .containsAll(List.of(ChatRoomEventType.MESSAGE_CREATED, ChatRoomEventType.READ_POSITION_UPDATED,
                        ChatRoomEventType.ROOM_STATE_UPDATED)));
        assertTrue(readerGlobalEvents.payloads.stream().map(ChatUserEvent::type).toList()
                .containsAll(List.of(ChatUserEventType.ROOM_SUMMARY_UPDATED,
                        ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED)));
    }

    @Test
    @Tag("210-chat-room-state-realtime-sync")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-1")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-9")
    @DisplayName("신규 메시지 상태 이벤트는 실제 개인 목록 큐에서 양쪽 summary와 상대 total만 전달한다")
    void userMessageCreated_deliversPersonalRoomSummariesAndCounterpartTotal() throws Exception {
        when(authenticateHandler.authenticate("sender-token")).thenReturn(MEMBER_ID);
        when(authenticateHandler.authenticate("counterpart-token")).thenReturn(COUNTERPART_ID);
        when(queryBus.send(any())).thenAnswer(invocation -> {
            Object query = invocation.getArgument(0);
            if (query instanceof GetServerChatMessageDeliveryQuery) {
                return stateDelivery();
            }
            if (query instanceof GetChatRoomRealtimeDeliveryQuery realtimeQuery) {
                int totalUnreadCount = realtimeQuery.viewerMemberId().equals(MEMBER_ID) ? 4 : 9;
                return new ChatRoomRealtimeDeliveryResult(summary(realtimeQuery.viewerMemberId()), totalUnreadCount);
            }
            throw new AssertionError("예상하지 못한 query: " + query);
        });

        StompSession senderSession = connect("sender-token");
        StompSession counterpartSession = connect("counterpart-token");
        CountingFrameHandler<ChatUserEvent> senderEvents = new CountingFrameHandler<>(ChatUserEvent.class, 1);
        CountingFrameHandler<ChatUserEvent> counterpartEvents = new CountingFrameHandler<>(ChatUserEvent.class, 2);
        subscribeAndAwait(senderSession, "/user/queue/chat-rooms", senderEvents);
        subscribeAndAwait(counterpartSession, "/user/queue/chat-rooms", counterpartEvents);

        roomStateEventListener.handle(new ChatUserMessageCreated(501L, MEMBER_ID));

        assertTrue(senderEvents.await());
        assertTrue(counterpartEvents.await());
        assertEquals(List.of(ChatUserEventType.ROOM_SUMMARY_UPDATED), senderEvents.payloads.stream()
                .map(ChatUserEvent::type).toList());
        assertEquals(List.of(ChatUserEventType.ROOM_SUMMARY_UPDATED,
                        ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED),
                counterpartEvents.payloads.stream().map(ChatUserEvent::type).toList());
    }

    @Test
    @Tag("210-chat-room-state-realtime-sync")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-5")
    @DisplayName("알림 변경은 실제 개인 방·목록 큐에서 요청 회원에게만 상태와 summary를 전달한다")
    void notificationChanged_deliversRoomStateAndSummaryToRequestingMember() throws Exception {
        when(queryBus.send(any())).thenAnswer(invocation -> {
            Object query = invocation.getArgument(0);
            if (query instanceof GetChatRoomDetailQuery) return detail(false);
            if (query instanceof GetChatRoomRealtimeDeliveryQuery) {
                return new ChatRoomRealtimeDeliveryResult(summary(MEMBER_ID), 4);
            }
            throw new AssertionError("예상하지 못한 query: " + query);
        });
        StompSession session = connect("valid-token");
        CapturingFrameHandler<ChatRoomEvent> roomEvent = new CapturingFrameHandler<>(ChatRoomEvent.class);
        CapturingFrameHandler<ChatUserEvent> userEvent = new CapturingFrameHandler<>(ChatUserEvent.class);
        subscribeAndAwait(session, DESTINATION, roomEvent);
        subscribeAndAwait(session, "/user/queue/chat-rooms", userEvent);

        roomStateEventListener.handle(new ChatRoomNotificationChanged(5L, MEMBER_ID));

        assertTrue(roomEvent.await());
        assertTrue(userEvent.await());
        assertEquals(ChatRoomEventType.ROOM_STATE_UPDATED, roomEvent.payload.type());
        assertEquals(ChatUserEventType.ROOM_SUMMARY_UPDATED, userEvent.payload.type());
    }

    @Test
    @Tag("210-chat-room-state-realtime-sync")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @DisplayName("명시적 나가기는 실제 개인 큐에서 actor 제거·총합과 남은 회원 LEFT·방 상태를 분리 전달한다")
    void participantLeft_deliversActorAndRemainingMemberEvents() throws Exception {
        when(authenticateHandler.authenticate("leaver-token")).thenReturn(MEMBER_ID);
        when(authenticateHandler.authenticate("remaining-token")).thenReturn(COUNTERPART_ID);
        doNothing().when(authorizeHandler).authorize(COUNTERPART_ID, 5L);
        when(queryBus.send(any())).thenAnswer(invocation -> {
            Object query = invocation.getArgument(0);
            if (query instanceof GetChatTotalUnreadCountQuery) return 4;
            if (query instanceof GetChatRoomDetailQuery) return detail(true);
            throw new AssertionError("예상하지 못한 query: " + query);
        });
        StompSession leaverSession = connect("leaver-token");
        StompSession remainingSession = connect("remaining-token");
        CountingFrameHandler<ChatUserEvent> leaverEvents = new CountingFrameHandler<>(ChatUserEvent.class, 2);
        CountingFrameHandler<ChatRoomEvent> remainingEvents = new CountingFrameHandler<>(ChatRoomEvent.class, 2);
        subscribeAndAwait(leaverSession, "/user/queue/chat-rooms", leaverEvents);
        subscribeAndAwait(remainingSession, DESTINATION, remainingEvents);

        roomStateEventListener.handle(new ChatRoomParticipantLeft(5L, MEMBER_ID, COUNTERPART_ID));

        assertTrue(leaverEvents.await());
        assertTrue(remainingEvents.await());
        assertEquals(List.of(ChatUserEventType.ROOM_REMOVED,
                        ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED),
                leaverEvents.payloads.stream().map(ChatUserEvent::type).toList());
        assertEquals(List.of(ChatRoomEventType.COUNTERPART_STATUS_CHANGED,
                        ChatRoomEventType.ROOM_STATE_UPDATED),
                remainingEvents.payloads.stream().map(ChatRoomEvent::type).toList());
    }

    private StompSession connect(String accessToken) throws Exception {
        return connect(accessToken, new ConnectionReadySessionHandler() { });
    }

    private StompSession connect(String accessToken, ConnectionReadySessionHandler handler) throws Exception {
        StompSession session = stompClient.connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        connectHeaders(accessToken),
                        handler)
                .get(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        handler.awaitConnected();
        session.setAutoReceipt(true);
        sessions.add(session);
        return session;
    }

    private StompSession.Subscription subscribeAndAwait(
            StompSession session, String destination, StompFrameHandler frameHandler) throws InterruptedException {
        StompSession.Subscription subscription = session.subscribe(destination, frameHandler);
        awaitReceipt(subscription, "SUBSCRIBE " + destination);
        subscriptions.add(new TrackedSubscription(session, subscription));
        return subscription;
    }

    private void unsubscribeAndAwait(StompSession.Subscription subscription) throws InterruptedException {
        int expectedSubscriptionCount = totalSubscriptionCount() - 1;
        subscription.unsubscribe();
        await("UNSUBSCRIBE broker registry 반영",
                () -> totalSubscriptionCount() == expectedSubscriptionCount);
        subscriptions.removeIf(trackedSubscription -> trackedSubscription.subscription().equals(subscription));
    }

    private static void awaitReceipt(StompSession.Receiptable receiptable, String operation)
            throws InterruptedException {
        CountDownLatch completion = new CountDownLatch(1);
        AtomicBoolean receiptLost = new AtomicBoolean(false);
        receiptable.addReceiptTask(completion::countDown);
        receiptable.addReceiptLostTask(() -> {
            receiptLost.set(true);
            completion.countDown();
        });

        assertTrue(completion.await(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                operation + " receipt를 제한 시간 안에 받지 못했다");
        assertTrue(!receiptLost.get(), operation + " receipt가 유실됐다");
    }

    private static StompHeaders connectHeaders(String accessToken) {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + accessToken);
        return connectHeaders;
    }

    private static ChatMessageStompRequest requestPayload() {
        return new ChatMessageStompRequest(
                "01933f5e-7b2a-7000-8000-000000000001",
                "01933f5e-7b2a-7000-8000-000000000002",
                MessageType.TEXT,
                "내일 3시 어떠세요?",
                null,
                null);
    }

    private static ChatMessageDeliveryResult delivery() {
        return new ChatMessageDeliveryResult(new ChatMessageResult(
                501L, 5L, MEMBER_ID, ChatMessageType.TEXT,
                new TextMessageContentResult("내일 3시 어떠세요?", false),
                "01933f5e-7b2a-7000-8000-000000000002",
                Instant.parse("2026-11-30T05:31:00Z")), List.of(MEMBER_ID));
    }

    private static ChatMessageDeliveryResult stateDelivery() {
        ChatMessageDeliveryResult delivery = delivery();
        return new ChatMessageDeliveryResult(delivery.message(), List.of(MEMBER_ID, COUNTERPART_ID));
    }

    private static ChatRoomSummaryResult summary(Long viewerMemberId) {
        Long counterpartId = viewerMemberId.equals(MEMBER_ID) ? COUNTERPART_ID : MEMBER_ID;
        return new ChatRoomSummaryResult(5L, 1L,
                new ChatRoomCounterpartSummary(counterpartId, "상대", false),
                new ChatRoomPostSummary(10L, "post/10.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(501L, "최근 메시지", Instant.parse("2026-11-30T05:31:00Z")),
                viewerMemberId.equals(MEMBER_ID) ? 0 : 3, true);
    }

    private static ChatRoomDetailResult detail(boolean counterpartLeft) {
        return new ChatRoomDetailResult(5L, 1L,
                counterpartLeft ? ChatRoomAccessStatus.READ_ONLY : ChatRoomAccessStatus.OPEN,
                counterpartLeft ? ChatInputDisabledReason.COUNTERPART_LEFT : null,
                new CounterpartDetail(counterpartLeft ? MEMBER_ID : COUNTERPART_ID, "상대", 3, counterpartLeft),
                true, ChatRoomLeaveImpact.NONE, 117L, usageStatus());
    }

    private static ChatMemberUsageStatus usageStatus() {
        return new ChatMemberUsageStatus(new ChatNoShowSummary(0, 0), 0, null);
    }

    private static ChatReadStompRequest readRequestPayload() {
        return new ChatReadStompRequest("01933f5e-7b2a-7000-8000-000000000003", 121L);
    }

    private static ChatReadDeliveryResult readDelivery() {
        ChatRoomSummaryResult summary = new ChatRoomSummaryResult(5L, 1L,
                new ChatRoomCounterpartSummary(COUNTERPART_ID, "상대", false),
                new ChatRoomPostSummary(10L, "post/10.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(121L, "최근 메시지", Instant.parse("2026-11-30T05:31:00Z")),
                0, true);
        return new ChatReadDeliveryResult(List.of(MEMBER_ID, COUNTERPART_ID), summary, 7);
    }

    private int sessionCount() {
        SimpUser user = userRegistry.getUser(MEMBER_ID.toString());
        return user == null ? 0 : user.getSessions().size();
    }

    private int subscriptionCount() {
        return subscriptionCount(MEMBER_ID);
    }

    private int subscriptionCount(Long memberId) {
        SimpUser user = userRegistry.getUser(memberId.toString());
        if (user == null) {
            return 0;
        }
        return user.getSessions().stream().mapToInt(session -> session.getSubscriptions().size()).sum();
    }

    private int totalSubscriptionCount() {
        return userRegistry.getUsers().stream()
                .flatMap(user -> user.getSessions().stream())
                .mapToInt(session -> session.getSubscriptions().size())
                .sum();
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
        await("비동기 조건 충족", ASYNC_TIMEOUT, condition);
    }

    private static void await(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        await("비동기 조건 충족", timeout, condition);
    }

    private static void await(String description, BooleanSupplier condition) throws InterruptedException {
        await(description, ASYNC_TIMEOUT, condition);
    }

    private static void await(String description, Duration timeout, BooleanSupplier condition)
            throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(condition.getAsBoolean(), description + "을 제한 시간 안에 확인하지 못했다");
    }

    private ThreadPoolTaskScheduler createClientHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("test-stomp-heartbeat-");
        scheduler.initialize();
        clientHeartbeatSchedulers.add(scheduler);
        return scheduler;
    }

    private WebSocketStompClient createStompClient(ThreadPoolTaskScheduler scheduler) {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter(JsonMapper.builder().build()));
        client.setTaskScheduler(scheduler);
        client.setDefaultHeartbeat(new long[]{10_000L, 10_000L});
        client.setReceiptTimeLimit(ASYNC_TIMEOUT.toMillis());
        client.start();
        additionalStompClients.add(client);
        return client;
    }

    private abstract static class ConnectionReadySessionHandler extends StompSessionHandlerAdapter {
        private final CountDownLatch connectedLatch = new CountDownLatch(1);

        @Override
        public final void afterConnected(StompSession session, StompHeaders connectedHeaders) {
            handleConnected(session, connectedHeaders);
            connectedLatch.countDown();
        }

        protected void handleConnected(StompSession session, StompHeaders connectedHeaders) {
        }

        private void awaitConnected() throws InterruptedException {
            assertTrue(connectedLatch.await(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                    "STOMP CONNECTED callback을 제한 시간 안에 받지 못했다");
        }
    }

    private static final class ErrorFrameHandler extends ConnectionReadySessionHandler {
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
            return latch.await(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        }

    }

    private static final class HeartbeatSessionHandler extends ConnectionReadySessionHandler {
        private volatile StompHeaders connectedHeaders;

        @Override
        protected void handleConnected(StompSession session, StompHeaders connectedHeaders) {
            this.connectedHeaders = connectedHeaders;
        }
    }

    private static final class CountingFrameHandler<T> implements StompFrameHandler {
        private final CountDownLatch latch;
        private final Class<T> payloadType;
        private final List<T> payloads = new java.util.concurrent.CopyOnWriteArrayList<>();

        private CountingFrameHandler(Class<T> payloadType, int expectedCount) {
            this.payloadType = payloadType;
            this.latch = new CountDownLatch(expectedCount);
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return payloadType;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            payloads.add(payloadType.cast(payload));
            latch.countDown();
        }

        private boolean await() throws InterruptedException {
            return latch.await(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        }

    }

    private static final class CapturingFrameHandler<T> implements StompFrameHandler {
        private final CountDownLatch latch = new CountDownLatch(1);
        private final Class<T> payloadType;
        private volatile T payload;

        private CapturingFrameHandler(Class<T> payloadType) {
            this.payloadType = payloadType;
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return payloadType;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            this.payload = payloadType.cast(payload);
            latch.countDown();
        }

        private boolean await() throws InterruptedException {
            return latch.await(ASYNC_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        }

        private boolean receivesNothingFor(long milliseconds) throws InterruptedException {
            return !latch.await(milliseconds, TimeUnit.MILLISECONDS);
        }
    }

    private record TrackedSubscription(
            StompSession session,
            StompSession.Subscription subscription) {
    }

    private static final class SubscriptionReceiptPublisher
            implements ApplicationListener<SessionSubscribeEvent> {

        private final MessageChannel clientOutboundChannel;

        private SubscriptionReceiptPublisher(MessageChannel clientOutboundChannel) {
            this.clientOutboundChannel = clientOutboundChannel;
        }

        @Override
        public void onApplicationEvent(SessionSubscribeEvent event) {
            StompHeaderAccessor subscribeHeaders = StompHeaderAccessor.wrap(event.getMessage());
            String receiptId = subscribeHeaders.getReceipt();
            if (receiptId == null) {
                return;
            }

            // Simple broker는 RECEIPT를 만들지 않으므로, 실제 구독 이벤트 이후 테스트 전용 frame을 보낸다.
            StompHeaderAccessor receiptHeaders = StompHeaderAccessor.create(StompCommand.RECEIPT);
            receiptHeaders.setSessionId(subscribeHeaders.getSessionId());
            receiptHeaders.setReceiptId(receiptId);
            receiptHeaders.setLeaveMutable(true);
            boolean sent = clientOutboundChannel.send(
                    MessageBuilder.createMessage(new byte[0], receiptHeaders.getMessageHeaders()));
            if (!sent) {
                throw new IllegalStateException("SUBSCRIBE receipt frame 전송에 실패했다");
            }
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({ChatWebSocketConfig.class, ChatMessageStompController.class,
            ChatReadStompController.class, ChatRoomSnapshotEventPublisher.class,
            ChatRoomStateEventListener.class, TestBeans.class})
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

        @Bean
        SubscriptionReceiptPublisher subscriptionReceiptPublisher(
                @Qualifier("clientOutboundChannel") MessageChannel clientOutboundChannel) {
            return new SubscriptionReceiptPublisher(clientOutboundChannel);
        }

        @Bean
        CommandBus commandBus() {
            return org.mockito.Mockito.mock(CommandBus.class);
        }

        @Bean
        QueryBus queryBus() {
            return org.mockito.Mockito.mock(QueryBus.class);
        }

        @Bean
        ChatEventMetadataFactory chatEventMetadataFactory() {
            ServiceTime serviceTime = new ServiceTime(Clock.fixed(
                    Instant.parse("2026-11-30T05:31:00Z"), ZoneId.of("Asia/Seoul")));
            return new ChatEventMetadataFactory(serviceTime);
        }

        @Bean
        ChatCommandErrorResponseFactory chatCommandErrorResponseFactory(
                ChatEventMetadataFactory metadataFactory) {
            return new ChatCommandErrorResponseFactory(metadataFactory, JsonMapper.builder().build());
        }

        @Bean
        ImageUrlResolver imageUrlResolver() {
            return new ImageUrlResolver("https://cdn.example");
        }
    }
}
