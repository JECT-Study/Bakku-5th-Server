package com.ject.chat.api.controller;

import com.ject.chat.api.exception.ChatExceptionHandler;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatRoomCounterpartSummary;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;
import com.ject.chat.application.dto.ChatRoomLastMessage;
import com.ject.chat.application.dto.ChatRoomListPage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.chat.application.dto.ChatRoomPage;
import com.ject.chat.application.dto.ChatRoomPostSummary;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.CounterpartDetail;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.dto.query.GetChatRoomsQuery;
import com.ject.chat.application.dto.query.GetPostChatRoomsQuery;
import com.ject.chat.application.dto.command.ReadChatMessagesCommand;
import com.ject.chat.application.dto.command.UpdateRoomNotificationCommand;
import com.ject.common.core.cqrs.command.Command;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.Query;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.auth.LoginMemberArgumentResolver;
import com.ject.common.web.image.ImageUrlResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
class ChatRoomControllerTest {

    private final FakeQueryBus queryBus = new FakeQueryBus();
    private final FakeCommandBus commandBus = new FakeCommandBus();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ChatRoomController(queryBus, commandBus, new ImageUrlResolver("https://cdn.example")))
                .setControllerAdvice(new ChatExceptionHandler())
                .setCustomArgumentResolvers(new LoginMemberArgumentResolver())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @Tag("179-chat-room-list")
    @Tag("AC:179-chat-room-list:AC-2")
    @Tag("AC:179-chat-room-list:AC-3")
    @Tag("AC:179-chat-room-list:AC-4")
    @Tag("AC:179-chat-room-list:AC-7")
    @DisplayName("CH-1 필터와 복합 커서를 Query로 보내 목록·이미지 URL·총 안 읽은 수를 응답한다")
    void getChatRooms_sendsFiltersAndCursorAndMapsResponse() throws Exception {
        ChatRoomCursor cursor = new ChatRoomCursor(Instant.parse("2026-11-29T03:00:00Z"), 501L);
        String encodedCursor = ChatRoomCursorCodec.encode(cursor);
        queryBus.result = new ChatRoomListPage(List.of(summary()), cursor, true, 107);

        mockMvc.perform(get("/api/v1/members/me/chat-rooms")
                        .requestAttr(LoginMember.ATTRIBUTE, 101L)
                        .queryParam("status", "RESERVED")
                        .queryParam("direction", "SENT")
                        .queryParam("cursor", encodedCursor)
                        .queryParam("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].chatRoomId").value(5))
                .andExpect(jsonPath("$.data.content[0].post.thumbnailUrl")
                        .value("https://cdn.example/api/v1/images/post/301.jpg"))
                .andExpect(jsonPath("$.data.content[0].lastMessage.preview").value("최근 메시지"))
                .andExpect(jsonPath("$.data.nextCursor").value(encodedCursor))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.totalUnreadCount").value(107));

        assertEquals(new GetChatRoomsQuery(101L, ChatRoomListStatus.RESERVED,
                ChatRoomDirection.SENT, cursor, 2), queryBus.received);
    }

    @Test
    @Tag("179-chat-room-list")
    @Tag("AC:179-chat-room-list:AC-10")
    @DisplayName("게시글별 목록은 로그인 회원과 게시글 ID를 Query로 보내 공통 커서 페이지를 응답한다")
    void getPostChatRooms_sendsPostQueryAndMapsCursorPage() throws Exception {
        queryBus.result = new ChatRoomPage(List.of(summary()), null, false);

        mockMvc.perform(get("/api/v1/posts/301/chat-rooms")
                        .requestAttr(LoginMember.ATTRIBUTE, 101L)
                        .queryParam("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].chatRoomId").value(5))
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist())
                .andExpect(jsonPath("$.data.hasNext").value(false));

        assertEquals(new GetPostChatRoomsQuery(101L, 301L, null, 20), queryBus.received);
    }

    @Test
    @Tag("179-chat-room-list")
    @Tag("AC:179-chat-room-list:AC-11")
    @DisplayName("손상 커서와 범위 밖 크기와 지원하지 않는 필터는 400이다")
    void getChatRooms_invalidInputs_returnBadRequest() throws Exception {
        for (String url : new String[]{
                "/api/v1/members/me/chat-rooms?cursor=broken",
                "/api/v1/members/me/chat-rooms?size=0",
                "/api/v1/members/me/chat-rooms?size=51",
                "/api/v1/members/me/chat-rooms?status=AVAILABLE",
                "/api/v1/members/me/chat-rooms?direction=UNKNOWN"
        }) {
            mockMvc.perform(get(url).requestAttr(LoginMember.ATTRIBUTE, 101L))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("CH-2 로그인 회원과 방 ID로 실제 상세 Query를 보내 응답한다")
    void getChatRoom_sendsAuthenticatedQueryAndMapsResponse() throws Exception {
        mockMvc.perform(get("/api/v1/chat-rooms/5").requestAttr(LoginMember.ATTRIBUTE, 101L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chatRoomId").value(5))
                .andExpect(jsonPath("$.data.status").value("READ_ONLY"))
                .andExpect(jsonPath("$.data.inputDisabledReason").value("COUNTERPART_RESTRICTED"))
                .andExpect(jsonPath("$.data.counterpart.nickname").value("하치와레러버"))
                .andExpect(jsonPath("$.data.notificationEnabled").value(false))
                .andExpect(jsonPath("$.data.leaveImpact").value("COMPLETE_EXCHANGE"))
                .andExpect(jsonPath("$.data.myLastReadMessageId").value(117));

        assertEquals(new GetChatRoomDetailQuery(5L, 101L), queryBus.received);
    }

    @Test
    @Tag("175-chat-message-read")
    @Tag("AC:175-chat-message-read:AC-1")
    @Tag("AC:175-chat-message-read:AC-6")
    @DisplayName("CH-5 로그인 회원과 요청 위치를 Command로 보내 실제 저장 위치와 안 읽은 수를 응답한다")
    void readMessages_sendsAuthenticatedCommandAndMapsResult() throws Exception {
        commandBus.result = new ReadMessagesResult(5L, 121L, 4);

        mockMvc.perform(post("/api/v1/chat-rooms/5/read")
                        .requestAttr(LoginMember.ATTRIBUTE, 101L)
                        .contentType(APPLICATION_JSON)
                        .content("{\"lastReadMessageId\":119}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chatRoomId").value(5))
                .andExpect(jsonPath("$.data.lastReadMessageId").value(121))
                .andExpect(jsonPath("$.data.unreadCount").value(4));

        assertEquals(new ReadChatMessagesCommand(5L, 101L, 119L), commandBus.received);
    }

    @Test
    @Tag("175-chat-message-read")
    @Tag("AC:175-chat-message-read:AC-2")
    @DisplayName("CH-5 null·0·음수 메시지 ID는 COMMON_001이다")
    void readMessages_nonPositiveMessageId_returnsCommon001() throws Exception {
        for (String body : new String[]{"{}", "{\"lastReadMessageId\":0}", "{\"lastReadMessageId\":-1}"}) {
            mockMvc.perform(post("/api/v1/chat-rooms/5/read")
                            .requestAttr(LoginMember.ATTRIBUTE, 101L)
                            .contentType(APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON_001"));
        }
    }

    @Test
    @DisplayName("CH-6 로그인 회원의 방 알림 Command 뒤 최신 상세 Query를 응답한다")
    void updateNotification_sendsAuthenticatedCommandAndQueriesUpdatedDetail() throws Exception {
        commandBus.result = 5L;
        queryBus.result = new ChatRoomDetailResult(5L, 1L, ChatRoomAccessStatus.OPEN,
                null, new CounterpartDetail(202L, "하치와레러버", 5, false), false,
                ChatRoomLeaveImpact.NONE, 117L);

        mockMvc.perform(put("/api/v1/chat-rooms/5/notification")
                        .requestAttr(LoginMember.ATTRIBUTE, 101L)
                        .contentType(APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chatRoomId").value(5))
                .andExpect(jsonPath("$.data.notificationEnabled").value(false));

        assertEquals(new UpdateRoomNotificationCommand(5L, 101L, false), commandBus.received);
        assertEquals(new GetChatRoomDetailQuery(5L, 101L), queryBus.received);
    }

    @Test
    @DisplayName("CH-6 enabled 누락과 null은 COMMON_001이다")
    void updateNotification_missingOrNullEnabled_returnsCommon001() throws Exception {
        for (String body : new String[]{"{}", "{\"enabled\":null}"}) {
            mockMvc.perform(put("/api/v1/chat-rooms/5/notification")
                            .requestAttr(LoginMember.ATTRIBUTE, 101L)
                            .contentType(APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON_001"));
        }
    }

    private static ChatRoomSummaryResult summary() {
        return new ChatRoomSummaryResult(
                5L,
                1L,
                new ChatRoomCounterpartSummary(202L, "하치와레러버", false),
                new ChatRoomPostSummary(301L, "post/301.jpg", ChatPostStatus.RESERVED),
                ChatRoomListStatus.RESERVED,
                new ChatRoomLastMessage(501L, "최근 메시지", Instant.parse("2026-11-29T03:00:00Z")),
                3,
                true);
    }

    private static class FakeQueryBus implements QueryBus {
        Query<?> received;
        Object result;
        @Override
        @SuppressWarnings("unchecked")
        public <R> R send(Query<R> query) {
            received = query;
            if (result != null) {
                return (R) result;
            }
            return (R) new ChatRoomDetailResult(5L, 1L, ChatRoomAccessStatus.READ_ONLY,
                    ChatInputDisabledReason.COUNTERPART_RESTRICTED,
                    new CounterpartDetail(202L, "하치와레러버", 5, false), false,
                    ChatRoomLeaveImpact.COMPLETE_EXCHANGE, 117L);
        }
    }

    private static class FakeCommandBus implements CommandBus {
        Command<?> received;
        Object result = new ReadMessagesResult(5L, 119L, 0);

        @Override
        @SuppressWarnings("unchecked")
        public <R> R send(Command<R> command) {
            received = command;
            return (R) result;
        }
    }
}
