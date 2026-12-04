package com.ject.user.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.api.exception.UserExceptionHandler;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.dto.OpsMemberState;
import com.ject.user.application.service.MemberOpsService;
import com.ject.user.application.service.MemberStateOpsService;
import com.ject.user.application.service.NoShowOpsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsMemberControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");

    private MockMvc mockMvc;
    private StubMemberOpsService memberOpsService;
    private StubNoShowOpsService noShowOpsService;

    @BeforeEach
    void setUp() {
        memberOpsService = new StubMemberOpsService();
        noShowOpsService = new StubNoShowOpsService();
        mockMvc = MockMvcBuilders.standaloneSetup(new OpsMemberController(memberOpsService,
                        new StubMemberStateOpsService(), noShowOpsService,
                        new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")))))
                .setControllerAdvice(new UserExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("회원 상태는 경고 누적 · 제한 여부 · 노쇼를 한 번에 준다")
    void getState() throws Exception {
        mockMvc.perform(get("/api/ops/members/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(7))
                .andExpect(jsonPath("$.data.status").value("RESTRICTED"))
                .andExpect(jsonPath("$.data.restrictedUntil").value("2026-12-12T12:00:00+09:00"))
                .andExpect(jsonPath("$.data.warningCount").value(2))
                .andExpect(jsonPath("$.data.noShow.confirmedCount").value(1))
                .andExpect(jsonPath("$.data.noShow.pendingCount").value(3))
                .andExpect(jsonPath("$.data.mannerScore").value(40));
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

    @Test
    @DisplayName("노쇼 인정은 약속 id와 메모를 넘긴다")
    void confirmNoShow() throws Exception {
        mockMvc.perform(post("/api/ops/members/7/no-show")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appointmentId\": 412, \"memo\": \"채팅 기록 확인\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(List.of("confirm:7:412:채팅 기록 확인"), noShowOpsService.calls);
    }

    @Test
    @DisplayName("노쇼 인정에 약속 id가 없으면 COMMON_001")
    void confirmNoShowWithoutAppointmentId() throws Exception {
        mockMvc.perform(post("/api/ops/members/7/no-show")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        assertTrue(noShowOpsService.calls.isEmpty());
    }

    @Test
    @DisplayName("노쇼 인정 취소는 회원 id와 기록 id를 넘긴다")
    void cancelNoShow() throws Exception {
        mockMvc.perform(delete("/api/ops/members/7/no-show/31")).andExpect(status().isOk());

        assertEquals(List.of("cancel:7:31"), noShowOpsService.calls);
    }

    private static class StubMemberStateOpsService extends MemberStateOpsService {

        StubMemberStateOpsService() {
            super(null, null, null);
        }

        @Override
        public OpsMemberState getState(Long memberId) {
            return new OpsMemberState(memberId, "RESTRICTED", Instant.parse("2026-12-12T03:00:00Z"), 2,
                    new NoShowSummary(1, 3), 5, 40, Instant.parse("2026-11-01T03:00:00Z"));
        }
    }

    private static class StubMemberOpsService extends MemberOpsService {

        private final List<String> calls = new ArrayList<>();

        StubMemberOpsService() {
            super(null, null, null, null, null);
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

    private static class StubNoShowOpsService extends NoShowOpsService {

        private final List<String> calls = new ArrayList<>();

        StubNoShowOpsService() {
            super(null, null, null, null, null);
        }

        @Override
        public void confirm(Long memberId, Long appointmentId, String memo) {
            calls.add("confirm:" + memberId + ":" + appointmentId + ":" + memo);
        }

        @Override
        public void cancel(Long memberId, Long noShowId) {
            calls.add("cancel:" + memberId + ":" + noShowId);
        }
    }
}
