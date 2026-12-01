package com.ject.user.api.controller;

import com.ject.user.api.exception.UserExceptionHandler;
import com.ject.user.application.service.MemberOpsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsMemberControllerTest {

    private MockMvc mockMvc;
    private StubMemberOpsService memberOpsService;

    @BeforeEach
    void setUp() {
        memberOpsService = new StubMemberOpsService();
        mockMvc = MockMvcBuilders.standaloneSetup(new OpsMemberController(memberOpsService))
                .setControllerAdvice(new UserExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("기간 이용 제한은 해제 일시를 그대로 넘긴다")
    void restrict() throws Exception {
        mockMvc.perform(post("/api/ops/members/7/restriction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"until\": \"2027-01-09T00:00:00+09:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(List.of("restrict:7:2027-01-08T15:00:00Z"), memberOpsService.calls);
    }

    @Test
    @DisplayName("해제 일시가 없거나 지난 때면 COMMON_001")
    void restrictWithInvalidUntil() throws Exception {
        mockMvc.perform(post("/api/ops/members/7/restriction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        mockMvc.perform(post("/api/ops/members/7/restriction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"until\": \"2020-01-01T00:00:00+09:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        assertTrue(memberOpsService.calls.isEmpty());
    }

    @Test
    @DisplayName("영구 정지 · 해제는 회원 id만 넘긴다")
    void banAndLift() throws Exception {
        mockMvc.perform(post("/api/ops/members/7/ban")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/ops/members/7/restriction")).andExpect(status().isOk());

        assertEquals(List.of("ban:7", "lift:7"), memberOpsService.calls);
    }

    private static class StubMemberOpsService extends MemberOpsService {

        private final List<String> calls = new ArrayList<>();

        StubMemberOpsService() {
            super(null, null, null, null);
        }

        @Override
        public void restrict(Long memberId, Instant until) {
            calls.add("restrict:" + memberId + ":" + until);
        }

        @Override
        public void ban(Long memberId) {
            calls.add("ban:" + memberId);
        }

        @Override
        public void liftRestriction(Long memberId) {
            calls.add("lift:" + memberId);
        }
    }
}
