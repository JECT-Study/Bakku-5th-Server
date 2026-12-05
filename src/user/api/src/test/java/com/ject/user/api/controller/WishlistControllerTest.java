package com.ject.user.api.controller;

import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.auth.LoginMemberArgumentResolver;
import com.ject.user.api.exception.UserExceptionHandler;
import com.ject.user.application.dto.AddedWishlistKeyword;
import com.ject.user.application.dto.WishlistKeywords;
import com.ject.user.application.dto.WishlistKeywords.WishlistKeywordItem;
import com.ject.user.application.service.WishlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WishlistControllerTest {

    private static final Long MEMBER_ID = 7L;

    private MockMvc mockMvc;
    private StubWishlistService wishlistService;

    @BeforeEach
    void setUp() {
        wishlistService = new StubWishlistService();
        mockMvc = MockMvcBuilders.standaloneSetup(new WishlistController(wishlistService))
                .setControllerAdvice(new UserExceptionHandler())
                .setCustomArgumentResolvers(new LoginMemberArgumentResolver())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("WL-1 키워드 목록과 최대 개수 · 알림 토글을 반환한다")
    void getKeywords() throws Exception {
        mockMvc.perform(get("/api/v1/members/me/wishlist-keywords")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.keywords", hasSize(1)))
                .andExpect(jsonPath("$.data.keywords[0].keywordId").value(1))
                .andExpect(jsonPath("$.data.keywords[0].keyword").value("치이카와"))
                .andExpect(jsonPath("$.data.maxCount").value(10))
                .andExpect(jsonPath("$.data.notificationEnabled").value(true));
        assertEquals(MEMBER_ID, wishlistService.requestedMemberId);
    }

    @Test
    @DisplayName("WL-2 키워드를 추가하면 201과 저장한 키워드를 반환한다")
    void addKeyword_returns201() throws Exception {
        mockMvc.perform(addRequest("{\"keyword\": \"우사기\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.keywordId").value(2))
                .andExpect(jsonPath("$.data.keyword").value("우사기"))
                .andExpect(jsonPath("$.data.bannedWordDetected").value(false));
        assertEquals("우사기", wishlistService.addedKeyword);
    }

    @Test
    @DisplayName("WL-2 키워드가 2자 미만이면 COMMON_001")
    void addKeyword_tooShort_returnsCommon001() throws Exception {
        mockMvc.perform(addRequest("{\"keyword\": \"치\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("WL-3 키워드를 삭제하면 성공만 반환한다")
    void deleteKeyword() throws Exception {
        mockMvc.perform(delete("/api/v1/members/me/wishlist-keywords/1")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        assertEquals(List.of(MEMBER_ID, 1L), wishlistService.deleted);
    }

    private static MockHttpServletRequestBuilder addRequest(String body) {
        return post("/api/v1/members/me/wishlist-keywords")
                .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    /**
     * 도메인 예외는 api 모듈에서 만들 수 없어 에러 코드 사례는 WishlistServiceTest에서 확인한다.
     */
    private static class StubWishlistService extends WishlistService {

        Long requestedMemberId;
        String addedKeyword;
        List<Long> deleted;

        StubWishlistService() {
            super(null, null, null);
        }

        @Override
        public WishlistKeywords getKeywords(Long memberId) {
            requestedMemberId = memberId;
            return new WishlistKeywords(List.of(new WishlistKeywordItem(1L, "치이카와")), 10, true);
        }

        @Override
        public AddedWishlistKeyword addKeyword(Long memberId, String keyword) {
            addedKeyword = keyword;
            return new AddedWishlistKeyword(2L, keyword);
        }

        @Override
        public void deleteKeyword(Long memberId, Long keywordId) {
            deleted = List.of(memberId, keywordId);
        }
    }
}
