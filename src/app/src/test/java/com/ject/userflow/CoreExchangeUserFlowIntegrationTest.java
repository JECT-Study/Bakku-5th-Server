package com.ject.userflow;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.ject.support.IntegrationTestSupport;
import com.ject.support.IntegrationImageStorage;
import com.ject.support.MutableTestClock;
import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.request.ChatMessageStompRequest;
import com.ject.chat.api.dto.request.ChatReadStompRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreExchangeUserFlowIntegrationTest extends IntegrationTestSupport {

    private HttpClient httpClient;
    private WebSocketStompClient stompClient;
    private StompSession ownerSession;
    private StompSession requesterSession;

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private IntegrationImageStorage imageStorage;

    @Autowired
    private MutableTestClock clock;

    @BeforeEach
    void setUp() {
        httpClient = HttpClient.newHttpClient();
        clock.setInstant(Instant.now());
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter(JsonMapper.builder().build()));
        stompClient.start();
    }

    @AfterEach
    void tearDown() {
        disconnect(ownerSession);
        disconnect(requesterSession);
        stompClient.stop();
    }

    @Test
    @Tag("264-backend-user-flow-integration-test")
    @Tag("AC:264-backend-user-flow-integration-test:AC-2")
    @Tag("AC:264-backend-user-flow-integration-test:AC-3")
    @Tag("AC:264-backend-user-flow-integration-test:AC-4")
    @Tag("AC:264-backend-user-flow-integration-test:AC-5")
    @Tag("AC:264-backend-user-flow-integration-test:AC-6")
    @DisplayName("A 게시글에 B가 교환을 요청하고 약속 확정 뒤 완료하면 양쪽 상태가 일관된다")
    void completeExchange_updatesPostsAppointmentAndMemberCounts() throws Exception {
        // given
        TestMember owner = issueMember("owner" + UUID.randomUUID().toString().substring(0, 5));
        TestMember requester = issueMember("request" + UUID.randomUUID().toString().substring(0, 3));
        long ownerPostId = createPost(owner, "게시자 피규어");
        long requesterPostId = createPost(requester, "요청자 키링");

        // when
        JsonNode exchange = post("/api/v1/exchanges", requester.token(), Map.of(
                "postId", ownerPostId,
                "offerType", "POST",
                "offeredPostIds", List.of(requesterPostId)
        )).path("data");

        // then
        assertEquals("ACTIVE", exchange.path("status").asText());
        long exchangeId = exchange.path("id").asLong();
        long chatRoomId = exchange.path("chatRoomId").asLong();
        assertTrue(exchangeId > 0);
        assertTrue(chatRoomId > 0);
        assertEquals(1, exchange.path("offeredItems").size());

        JsonNode requesterRoom = get("/api/v1/chat-rooms/" + chatRoomId, requester.token()).path("data");
        JsonNode ownerRoom = get("/api/v1/chat-rooms/" + chatRoomId, owner.token()).path("data");
        assertEquals(exchangeId, requesterRoom.path("exchangeId").asLong());
        assertEquals(exchangeId, ownerRoom.path("exchangeId").asLong());
        assertEquals("OPEN", requesterRoom.path("status").asText());
        assertEquals("OPEN", ownerRoom.path("status").asText());

        JsonNode requesterRooms = get("/api/v1/members/me/chat-rooms", requester.token()).path("data");
        JsonNode ownerRooms = get("/api/v1/members/me/chat-rooms", owner.token()).path("data");
        assertTrue(containsChatRoom(requesterRooms, chatRoomId));
        assertTrue(containsChatRoom(ownerRooms, chatRoomId));

        JsonNode exchangeDetail = get("/api/v1/exchanges/" + exchangeId, owner.token()).path("data");
        assertEquals(chatRoomId, exchangeDetail.path("chatRoomId").asLong());
        assertEquals("ACTIVE", exchangeDetail.path("status").asText());
        assertFalse(exchangeDetail.path("offeredItems").isEmpty());

        ownerSession = connect(owner.token());
        requesterSession = connect(requester.token());
        BlockingQueue<JsonNode> ownerRoomEvents = subscribe(ownerSession, chatRoomId);
        BlockingQueue<JsonNode> requesterRoomEvents = subscribe(requesterSession, chatRoomId);
        requesterSession.send("/app/chat-rooms/" + chatRoomId + "/messages", new ChatMessageStompRequest(
                uuidV7(), uuidV7(), MessageType.TEXT, "교환 가능할까요?", null, null));

        JsonNode ownerMessageCreated = awaitEvent(ownerRoomEvents, "MESSAGE_CREATED");
        JsonNode requesterMessageCreated = awaitEvent(requesterRoomEvents, "MESSAGE_CREATED");
        assertEquals(chatRoomId, ownerMessageCreated.path("chatRoomId").asLong());
        assertEquals(chatRoomId, requesterMessageCreated.path("chatRoomId").asLong());
        long messageId = ownerMessageCreated.path("data").path("messageId").asLong();
        assertTrue(messageId > 0);
        assertTrue(containsMessage(get("/api/v1/chat-rooms/" + chatRoomId + "/messages", owner.token())
                .path("data").path("content"), messageId));

        ownerSession.send("/app/chat-rooms/" + chatRoomId + "/read",
                new ChatReadStompRequest(uuidV7(), messageId));
        assertEquals(chatRoomId, awaitEvent(ownerRoomEvents, "READ_POSITION_UPDATED").path("chatRoomId").asLong());
        assertEquals(chatRoomId, awaitEvent(requesterRoomEvents, "READ_POSITION_UPDATED").path("chatRoomId").asLong());
        assertEquals(0, chatRoomSummary(get("/api/v1/members/me/chat-rooms", owner.token()).path("data"), chatRoomId)
                .path("unreadCount").asInt());

        long offeredItemId = exchange.path("offeredItems").get(0).path("id").asLong();
        JsonNode proposedAppointment = post("/api/v1/exchanges/" + exchangeId + "/appointments", requester.token(), Map.of(
                "timeType", "NOW",
                "place", Map.of(
                        "name", "홍대입구역 2번 출구",
                        "address", "서울특별시 마포구 양화로 160",
                        "lat", 37.5563,
                        "lng", 126.9236
                ),
                "offeredItemIds", List.of(offeredItemId)
        )).path("data");
        long appointmentId = proposedAppointment.path("id").asLong();
        assertEquals("PROPOSED", proposedAppointment.path("status").asText());

        JsonNode confirmedAppointment = post("/api/v1/appointments/" + appointmentId + "/accept", owner.token(), Map.of())
                .path("data");
        assertEquals("CONFIRMED", confirmedAppointment.path("status").asText());
        assertEquals("RESERVED", getPostStatus(ownerPostId, requester.token()));
        assertEquals("RESERVED", getPostStatus(requesterPostId, owner.token()));

        JsonNode currentForRequester = get("/api/v1/exchanges/" + exchangeId + "/appointments/current", requester.token())
                .path("data");
        JsonNode currentForOwner = get("/api/v1/exchanges/" + exchangeId + "/appointments/current", owner.token()).path("data");
        assertEquals(appointmentId, currentForRequester.path("id").asLong());
        assertEquals(appointmentId, currentForOwner.path("id").asLong());
        assertEquals("CONFIRMED", currentForRequester.path("status").asText());
        assertEquals("CONFIRMED", currentForOwner.path("status").asText());

        clock.setInstant(clock.instant().plus(Duration.ofMinutes(31)));
        JsonNode completedAppointment = post("/api/v1/appointments/" + appointmentId + "/confirmation", requester.token(), Map.of(
                "answer", "DONE"
        )).path("data");
        assertEquals("COMPLETED", completedAppointment.path("status").asText());
        assertEquals("COMPLETED", getPostStatus(ownerPostId, requester.token()));
        assertEquals("COMPLETED", getPostStatus(requesterPostId, owner.token()));
        assertEquals("COMPLETED", get("/api/v1/exchanges/" + exchangeId, owner.token()).path("data").path("status").asText());
        assertEquals(1, get("/api/v1/members/me", owner.token()).path("data").path("completedCount").asInt());
        assertEquals(1, get("/api/v1/members/me", requester.token()).path("data").path("completedCount").asInt());
        assertEquals(52, get("/api/v1/members/me", owner.token()).path("data").path("mannerScore").asInt());
        assertEquals(52, get("/api/v1/members/me", requester.token()).path("data").path("mannerScore").asInt());
    }

    private TestMember issueMember(String nickname) throws Exception {
        JsonNode data = post("/api/v1/dev/tokens", null, Map.of("nickname", nickname)).path("data");
        return new TestMember(data.path("accessToken").asText(), data.path("member").path("userId").asLong());
    }

    private long createPost(TestMember member, String title) throws Exception {
        String imageKey = "post/tmp/" + member.id() + "/" + UUID.randomUUID() + ".jpg";
        imageStorage.put(imageKey, new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff}, "image/jpeg");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("imageKeys", List.of(imageKey));
        body.put("title", title);
        body.put("category", "CHARACTER");
        body.put("opened", false);
        body.put("tags", List.of("통합테스트"));
        body.put("description", "핵심 사용자 플로우 통합 테스트용 게시글");
        body.put("wantedItem", "아무거나");
        body.put("place", Map.of(
                "lat", 37.5563,
                "lng", 126.9236,
                "name", "홍대입구역",
                "regionName", "서울특별시 마포구",
                "memo", "2번 출구"
        ));

        HttpRequest request = requestBuilder("/api/v1/posts", member.token())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(HttpStatus.CREATED.value(), response.statusCode(), response::body);
        JsonNode responseBody = jsonMapper.readTree(response.body());
        assertTrue(responseBody.path("success").asBoolean());
        return responseBody.path("data").path("id").asLong();
    }

    private JsonNode post(String path, String token, Map<String, ?> body) throws Exception {
        HttpRequest request = requestBuilder(path, token)
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertTrue(response.statusCode() >= 200 && response.statusCode() < 300, response::body);
        JsonNode responseBody = jsonMapper.readTree(response.body());
        assertTrue(responseBody.path("success").asBoolean(), responseBody::toPrettyString);
        return responseBody;
    }

    private JsonNode get(String path, String token) throws Exception {
        HttpResponse<String> response = httpClient.send(
                requestBuilder(path, token).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(HttpStatus.OK.value(), response.statusCode());
        JsonNode responseBody = jsonMapper.readTree(response.body());
        assertTrue(responseBody.path("success").asBoolean(), responseBody::toPrettyString);
        return responseBody;
    }

    private String getPostStatus(long postId, String token) throws Exception {
        return get("/api/v1/posts/" + postId, token).path("data").path("status").asText();
    }

    private StompSession connect(String token) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        return stompClient.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                        new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);
    }

    private BlockingQueue<JsonNode> subscribe(StompSession session, long chatRoomId) {
        BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        session.subscribe("/user/queue/chat-rooms/" + chatRoomId, new JsonNodeFrameHandler(events));
        return events;
    }

    private JsonNode awaitEvent(BlockingQueue<JsonNode> events, String type) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            JsonNode event = events.poll(200, TimeUnit.MILLISECONDS);
            if (event != null && type.equals(event.path("type").asText())) {
                return event;
            }
        }
        throw new AssertionError(type + " STOMP 이벤트를 제한 시간 안에 받지 못했습니다.");
    }

    private static String uuidV7() {
        String random = UUID.randomUUID().toString().replace("-", "");
        return random.substring(0, 8) + "-" + random.substring(8, 12) + "-7" + random.substring(13, 16)
                + "-8" + random.substring(17, 20) + "-" + random.substring(20, 32);
    }

    private static void disconnect(StompSession session) {
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
    }

    private HttpRequest.Builder requestBuilder(String path, String token) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header(HttpHeaders.CONTENT_TYPE, "application/json");
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request;
    }

    private static boolean containsChatRoom(JsonNode page, long chatRoomId) {
        JsonNode content = page.path("content");
        assertNotNull(content);
        for (JsonNode room : content) {
            if (room.path("chatRoomId").asLong() == chatRoomId) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsMessage(JsonNode messages, long messageId) {
        for (JsonNode message : messages) {
            if (message.path("messageId").asLong() == messageId) {
                return true;
            }
        }
        return false;
    }

    private static JsonNode chatRoomSummary(JsonNode page, long chatRoomId) {
        for (JsonNode room : page.path("content")) {
            if (room.path("chatRoomId").asLong() == chatRoomId) {
                return room;
            }
        }
        throw new AssertionError("채팅방 목록에서 채팅방을 찾지 못했습니다. chatRoomId=" + chatRoomId);
    }

    private record TestMember(String token, long id) {
    }

    private final class JsonNodeFrameHandler implements StompFrameHandler {

        private final BlockingQueue<JsonNode> events;

        private JsonNodeFrameHandler(BlockingQueue<JsonNode> events) {
            this.events = events;
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            try {
                events.add(jsonMapper.readTree((byte[]) payload));
            } catch (Exception exception) {
                throw new IllegalStateException("STOMP 이벤트 역직렬화에 실패했습니다.", exception);
            }
        }
    }
}
