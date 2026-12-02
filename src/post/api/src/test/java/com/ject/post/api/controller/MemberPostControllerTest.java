package com.ject.post.api.controller;

import com.ject.common.core.cqrs.query.Query;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.auth.LoginMemberArgumentResolver;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.post.api.exception.PostExceptionHandler;
import com.ject.post.application.dto.MyPostCountsResult;
import com.ject.post.application.dto.MyPostPageResult;
import com.ject.post.application.dto.MyPostSummaryResult;
import com.ject.post.application.dto.PostPageResult;
import com.ject.post.application.dto.PostSummaryResult;
import com.ject.post.application.dto.query.GetMemberPostsQuery;
import com.ject.post.application.dto.query.GetMyPostCountsQuery;
import com.ject.post.application.dto.query.GetMyPostsQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MemberPostControllerTest {

    private static final Long MEMBER_ID = 3L;
    private static final String CURSOR_ID_10 = "eyJpZCI6MTB9";

    private final FakeQueryBus queryBus = new FakeQueryBus();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MemberPostController controller = new MemberPostController(queryBus,
                new ImageUrlResolver("http://localhost:8080"));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new PostExceptionHandler())
                .setCustomArgumentResolvers(new LoginMemberArgumentResolver())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("PO-13 내 게시글: 토큰 회원 · 탭 · 커서 · size를 Query로 넘기고, 카드에 채팅 수와 다음 커서를 준다")
    void getMyPosts() throws Exception {
        queryBus.myPosts = new MyPostPageResult(List.of(new MyPostSummaryResult(summary(11L, "RESERVED"), 0)), 11L, true);

        login(get("/api/v1/members/me/posts").param("status", "RESERVED").param("cursor", CURSOR_ID_10)
                .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(11))
                .andExpect(jsonPath("$.data.content[0].status").value("RESERVED"))
                .andExpect(jsonPath("$.data.content[0].chatCount").value(0))
                .andExpect(jsonPath("$.data.content[0].thumbnailUrl")
                        .value("http://localhost:8080/api/v1/images/post/11/8f14e45f.jpg"))
                .andExpect(jsonPath("$.data.nextCursor").value("eyJpZCI6MTF9"))
                .andExpect(jsonPath("$.data.hasNext").value(true));

        assertEquals(new GetMyPostsQuery(MEMBER_ID, "RESERVED", 10L, 10), queryBus.received);
    }

    @Test
    @DisplayName("PO-13 내 게시글: status를 생략하면 AVAILABLE, size는 20")
    void getMyPosts_defaults() throws Exception {
        login(get("/api/v1/members/me/posts")).andExpect(status().isOk());

        assertEquals(new GetMyPostsQuery(MEMBER_ID, "AVAILABLE", null, 20), queryBus.received);
    }

    @Test
    @DisplayName("PO-13 내 게시글: DELETED · 없는 탭이면 COMMON_001")
    void getMyPosts_invalidStatus_returnsCommon001() throws Exception {
        expectCommon001(login(get("/api/v1/members/me/posts").param("status", "DELETED")));
        expectCommon001(login(get("/api/v1/members/me/posts").param("status", "HIDDEN")));
        assertNull(queryBus.received);
    }

    @Test
    @DisplayName("PO-13 내 게시글 개수: 탭별 개수를 준다")
    void getMyPostCounts() throws Exception {
        queryBus.counts = new MyPostCountsResult(3, 1, 5);

        login(get("/api/v1/members/me/posts/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(3))
                .andExpect(jsonPath("$.data.reserved").value(1))
                .andExpect(jsonPath("$.data.completed").value(5));

        assertEquals(new GetMyPostCountsQuery(MEMBER_ID), queryBus.received);
    }

    @Test
    @DisplayName("PO-14 게시자 게시글: 보는 사람 · 게시자 · 커서 · size를 Query로 넘기고, 마지막 페이지면 nextCursor null")
    void getMemberPosts() throws Exception {
        queryBus.memberPosts = new PostPageResult(List.of(summary(30L, "AVAILABLE")), null, false);

        login(get("/api/v1/members/7/posts").param("cursor", CURSOR_ID_10))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(30))
                .andExpect(jsonPath("$.data", hasEntry(equalTo("nextCursor"), nullValue())))
                .andExpect(jsonPath("$.data.hasNext").value(false));

        assertEquals(new GetMemberPostsQuery(MEMBER_ID, 7L, 10L, 20), queryBus.received);
    }

    @Test
    @DisplayName("size가 1~50을 벗어나거나 cursor 형식이 틀리면 COMMON_001")
    void invalidSizeOrCursor_returnsCommon001() throws Exception {
        expectCommon001(login(get("/api/v1/members/me/posts").param("size", "51")));
        expectCommon001(login(get("/api/v1/members/7/posts").param("cursor", "not-a-cursor")));
    }

    @Test
    @DisplayName("로그인 정보가 없으면 AUTH_001")
    void withoutLogin_returnsAuth001() throws Exception {
        mockMvc.perform(get("/api/v1/members/me/posts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));
    }

    private ResultActions login(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID));
    }

    private static void expectCommon001(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    private static PostSummaryResult summary(Long id, String status) {
        return new PostSummaryResult(id, "post/" + id + "/8f14e45f.jpg", "치이카와 하치와레 가챠 키링",
                "서울특별시 마포구 동교동", status, false, null, null, true,
                OffsetDateTime.parse("2026-11-02T14:30:00+09:00"));
    }

    static class FakeQueryBus implements QueryBus {

        MyPostPageResult myPosts = new MyPostPageResult(List.of(), null, false);
        MyPostCountsResult counts = new MyPostCountsResult(0, 0, 0);
        PostPageResult memberPosts = new PostPageResult(List.of(), null, false);
        Query<?> received;

        @Override
        @SuppressWarnings("unchecked")
        public <R> R send(Query<R> query) {
            received = query;
            if (query instanceof GetMyPostsQuery) {
                return (R) myPosts;
            }
            if (query instanceof GetMyPostCountsQuery) {
                return (R) counts;
            }
            return (R) memberPosts;
        }
    }
}
