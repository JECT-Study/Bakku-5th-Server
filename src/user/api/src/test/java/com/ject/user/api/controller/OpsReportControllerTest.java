package com.ject.user.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.api.exception.UserExceptionHandler;
import com.ject.user.application.dto.ReportPage;
import com.ject.user.application.dto.ResolveReportCommand;
import com.ject.user.application.service.ReportOpsService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsReportControllerTest {

    private static final Instant REPORTED_AT = Instant.parse("2026-12-01T03:00:00Z");

    private MockMvc mockMvc;
    private StubReportOpsService reportOpsService;

    @BeforeEach
    void setUp() {
        reportOpsService = new StubReportOpsService();
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(REPORTED_AT, ZoneId.of("Asia/Seoul")));
        mockMvc = MockMvcBuilders.standaloneSetup(new OpsReportController(reportOpsService, serviceTime))
                .setControllerAdvice(new UserExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("신고 목록은 처리 상태 · 조치 · 신고 내용을 함께 준다")
    void getReports() throws Exception {
        mockMvc.perform(get("/api/ops/reports").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reports", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.reports[0].reportId").value(7))
                .andExpect(jsonPath("$.data.reports[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.reports[0].reason").value("INAPPROPRIATE_CONTENT"))
                .andExpect(jsonPath("$.data.reports[0].reportedMemberId").value(3))
                .andExpect(jsonPath("$.data.reports[0].reportedAt").value("2026-12-01T12:00:00+09:00"))
                .andExpect(jsonPath("$.data.hasNext").value(false));

        assertEquals(List.of("getReports:PENDING:null:20"), reportOpsService.calls);
    }

    @Test
    @DisplayName("처리 상태 · 커서 · 개수를 그대로 넘긴다")
    void getReportsWithCursor() throws Exception {
        mockMvc.perform(get("/api/ops/reports").param("cursor", "12").param("size", "50"))
                .andExpect(status().isOk());

        assertEquals(List.of("getReports:null:12:50"), reportOpsService.calls);
    }

    @Test
    @DisplayName("알 수 없는 처리 상태면 COMMON_001")
    void getReportsWithUnknownStatus() throws Exception {
        mockMvc.perform(get("/api/ops/reports").param("status", "DONE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        assertTrue(reportOpsService.calls.isEmpty());
    }

    @Test
    @DisplayName("신고를 처리하면 조치 · 회원 · 해제 일시 · 메모를 넘긴다")
    void resolve() throws Exception {
        mockMvc.perform(post("/api/ops/reports/7/resolution")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "RESTRICTED", "memberId": 3, "until": "2027-01-09T00:00:00+09:00",
                                 "memo": "욕설 반복"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(List.of("resolve:7:RESTRICTED:3:2027-01-08T15:00:00Z:욕설 반복"), reportOpsService.calls);
    }

    @Test
    @DisplayName("조치가 없거나 알 수 없으면 COMMON_001")
    void resolveWithInvalidAction() throws Exception {
        mockMvc.perform(post("/api/ops/reports/7/resolution")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        mockMvc.perform(post("/api/ops/reports/7/resolution")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\": \"DELETE_ACCOUNT\"}"))
                .andExpect(status().isBadRequest())
                // 알 수 없는 enum 값은 본문을 읽지 못해 COMMON_002로 답한다
                .andExpect(jsonPath("$.code").value("COMMON_002"));

        assertTrue(reportOpsService.calls.isEmpty());
    }

    @Test
    @DisplayName("해제 일시가 지난 때면 COMMON_001")
    void resolveWithPastUntil() throws Exception {
        mockMvc.perform(post("/api/ops/reports/7/resolution")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\": \"RESTRICTED\", \"until\": \"2020-01-01T00:00:00+09:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        assertTrue(reportOpsService.calls.isEmpty());
    }

    private static class StubReportOpsService extends ReportOpsService {

        private final List<String> calls = new ArrayList<>();

        StubReportOpsService() {
            super(null, null, null, null);
        }

        @Override
        public ReportPage getReports(String status, Long cursor, int size) {
            calls.add("getReports:" + status + ":" + cursor + ":" + size);
            return new ReportPage(List.of(new ReportPage.ReportItem(7L, "PENDING", null, "MEMBER", 3L,
                    "INAPPROPRIATE_CONTENT", null, 101L, 3L, REPORTED_AT, null, null)), null, false);
        }

        @Override
        public void resolve(ResolveReportCommand command) {
            calls.add("resolve:" + command.reportId() + ":" + command.action() + ":" + command.memberId()
                    + ":" + command.until() + ":" + command.memo());
        }
    }
}
