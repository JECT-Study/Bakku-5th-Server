package com.ject.user.infrastructure.ops;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.event.ReportReceived;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DiscordOpsAlertSenderTest {

    private static final String WEBHOOK_URL = "https://discord.com/api/webhooks/1/secret";
    private static final Instant REPORTED_AT = Instant.parse("2026-12-05T05:20:00Z");
    private static final ServiceTime SERVICE_TIME =
            new ServiceTime(Clock.fixed(REPORTED_AT, ZoneId.of("Asia/Seoul")));

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    @Test
    @DisplayName("신고 번호 · 대상 종류 · 사유 분류 · 접수 시각만 보낸다")
    void reportReceived() {
        // given
        server.expect(requestTo(WEBHOOK_URL))
                .andExpect(content().json("""
                        {"content":"새 신고가 접수되었습니다\n- 신고 번호: #312\n- 대상: 채팅\n- 사유: 외부 거래 유도\
                        \n- 접수 시각: 2026-12-05 14:20 KST"}"""))
                .andRespond(withSuccess());

        // when
        sender(WEBHOOK_URL).reportReceived(new ReportReceived(312L, "CHAT_ROOM", "EXTERNAL_TRADE", REPORTED_AT));

        // then
        server.verify();
    }

    @Test
    @DisplayName("웹훅 주소가 없으면 보내지 않는다")
    void reportReceived_withoutWebhook() {
        // given · when
        sender("").reportReceived(new ReportReceived(312L, "POST", "SALES_INDUCEMENT", REPORTED_AT));

        // then
        server.verify();
    }

    @Test
    @DisplayName("전송이 실패해도 예외를 던지지 않고 신고 처리를 막지 않는다")
    void reportReceived_failure() {
        // given
        server.expect(requestTo(WEBHOOK_URL)).andRespond(withServerError());

        // when & then
        assertDoesNotThrow(() ->
                sender(WEBHOOK_URL).reportReceived(new ReportReceived(312L, "MEMBER", "FRAUD", REPORTED_AT)));
        server.verify();
    }

    private DiscordOpsAlertSender sender(String webhookUrl) {
        return new DiscordOpsAlertSender(builder.build(), new OpsAlertProperties(webhookUrl), SERVICE_TIME);
    }
}
