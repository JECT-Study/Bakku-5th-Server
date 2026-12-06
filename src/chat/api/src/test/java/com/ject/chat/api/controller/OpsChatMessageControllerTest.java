package com.ject.chat.api.controller;

import com.ject.chat.api.controller.api.OpsChatMessageApi;
import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.api.exception.ChatExceptionHandler;
import com.ject.chat.application.dto.ChatMessagePage;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ImageMessageContentResult;
import com.ject.chat.application.dto.query.GetOpsChatMessagesQuery;
import com.ject.common.core.cqrs.query.Query;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import io.swagger.v3.oas.annotations.Hidden;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsChatMessageControllerTest {

    private final FakeQueryBus queryBus = new FakeQueryBus();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new OpsChatMessageController(queryBus, new ImageUrlResolver("https://image.test")))
                .setControllerAdvice(new ChatExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("운영자는 참여자 정보 없이 최신순 메시지 cursor 페이지를 조회한다")
    void getMessages_returnsCursorPageWithoutMemberArgument() throws Exception {
        String cursor = ChatMessageCursor.encode(90L);

        mockMvc.perform(get("/api/ops/chat-rooms/5/messages")
                        .param("cursor", cursor)
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].messageId").value(121))
                .andExpect(jsonPath("$.data.content[0].content.imageUrls[0]")
                        .value("https://image.test/api/v1/images/chat/5/a.jpg"))
                .andExpect(jsonPath("$.data.nextCursor").value(ChatMessageCursor.encode(80L)))
                .andExpect(jsonPath("$.data.hasNext").value(true));

        assertEquals(new GetOpsChatMessagesQuery(5L, 90L, 20), queryBus.received);
    }

    @Test
    @DisplayName("운영 조회의 잘못된 cursor는 COMMON_001로 거절한다")
    void getMessages_invalidCursor_returnsCommon001() throws Exception {
        mockMvc.perform(get("/api/ops/chat-rooms/5/messages").param("cursor", "not-base64"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("운영 메시지 API는 Swagger 공개 대상에서 제외한다")
    void opsApi_isHiddenFromSwagger() {
        assertTrue(OpsChatMessageApi.class.isAnnotationPresent(Hidden.class));
    }

    private static class FakeQueryBus implements QueryBus {
        Query<?> received;
        ChatMessagePage page = new ChatMessagePage(List.of(new ChatMessageResult(
                121L, 5L, 202L, ChatMessageType.IMAGE,
                new ImageMessageContentResult(List.of("chat/5/a.jpg")), "client-121",
                Instant.parse("2026-12-06T00:00:00Z"))), 80L, true);

        @Override
        @SuppressWarnings("unchecked")
        public <R> R send(Query<R> query) {
            received = query;
            return (R) page;
        }
    }
}
