package com.ject.notification.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.auth.LoginMemberArgumentResolver;
import com.ject.notification.api.exception.NotificationExceptionHandler;
import com.ject.notification.application.dto.NotificationSettingView;
import com.ject.notification.application.service.NotificationSettingService;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationSettingControllerTest {

    private static final Long MEMBER_ID = 101L;
    private static final Instant NOW = Instant.parse("2026-12-02T13:00:00Z");
    private static final Instant CHANGED_AT = Instant.parse("2026-12-01T05:00:00Z");

    private MockMvc mockMvc;
    private StubNotificationSettingService settingService;

    @BeforeEach
    void setUp() {
        settingService = new StubNotificationSettingService();
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationSettingController(settingService, serviceTime))
                .setControllerAdvice(new NotificationExceptionHandler())
                .setCustomArgumentResolvers(new LoginMemberArgumentResolver())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("NT-5 토글 6종을 변경 일시와 함께 반환한다")
    void getSettings() throws Exception {
        mockMvc.perform(get("/api/v1/members/me/notification-settings")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.settings", hasSize(6)))
                .andExpect(jsonPath("$.data.settings[0].type").value("EXCHANGE_REQUEST"))
                .andExpect(jsonPath("$.data.settings[0].enabled").value(true))
                .andExpect(jsonPath("$.data.settings[0].changedAt").value(nullValue()))
                .andExpect(jsonPath("$.data.settings[2].type").value("APPOINTMENT"))
                .andExpect(jsonPath("$.data.settings[2].enabled").value(false))
                .andExpect(jsonPath("$.data.settings[2].changedAt").value("2026-12-01T14:00:00+09:00"));

        assertEquals(List.of("getSettings:101"), settingService.calls);
    }

    @Test
    @DisplayName("NT-6 바꾼 항목과 값 · 변경 일시를 반환한다")
    void updateSetting() throws Exception {
        mockMvc.perform(patch("/api/v1/members/me/notification-settings")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"APPOINTMENT\", \"enabled\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("APPOINTMENT"))
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.changedAt").value("2026-12-01T14:00:00+09:00"));

        assertEquals(List.of("updateSetting:101:APPOINTMENT:false"), settingService.calls);
    }

    @Test
    @DisplayName("NT-6 type 값이 틀리면 COMMON_002")
    void updateSetting_unknownType_returnsCommon002() throws Exception {
        mockMvc.perform(patch("/api/v1/members/me/notification-settings")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"SOUND\", \"enabled\": false}"))
                .andExpect(status().isBadRequest())
                // 알 수 없는 enum 값은 본문을 읽지 못해 COMMON_002로 답한다
                .andExpect(jsonPath("$.code").value("COMMON_002"));

        assertTrue(settingService.calls.isEmpty());
    }

    @Test
    @DisplayName("NT-6 enabled가 없으면 COMMON_001")
    void updateSetting_missingEnabled_returnsCommon001() throws Exception {
        mockMvc.perform(patch("/api/v1/members/me/notification-settings")
                        .requestAttr(LoginMember.ATTRIBUTE, MEMBER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"APPOINTMENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        assertTrue(settingService.calls.isEmpty());
    }

    private static class StubNotificationSettingService extends NotificationSettingService {

        private final List<String> calls = new ArrayList<>();

        StubNotificationSettingService() {
            super(null, null, null);
        }

        @Override
        public List<NotificationSettingView> getSettings(Long memberId) {
            calls.add("getSettings:" + memberId);
            return List.of(
                    new NotificationSettingView("EXCHANGE_REQUEST", true, null),
                    new NotificationSettingView("CHAT", true, null),
                    new NotificationSettingView("APPOINTMENT", false, CHANGED_AT),
                    new NotificationSettingView("WISHLIST_KEYWORD", true, null),
                    new NotificationSettingView("NOW_EXCHANGE_REPEAT", true, null),
                    new NotificationSettingView("MARKETING", false, CHANGED_AT));
        }

        @Override
        public NotificationSettingView updateSetting(Long memberId, String type, boolean enabled) {
            calls.add("updateSetting:" + memberId + ":" + type + ":" + enabled);
            return new NotificationSettingView(type, enabled, CHANGED_AT);
        }
    }
}
