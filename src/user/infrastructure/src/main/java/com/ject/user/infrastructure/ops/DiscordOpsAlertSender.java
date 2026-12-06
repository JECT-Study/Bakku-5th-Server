package com.ject.user.infrastructure.ops;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.event.ReportReceived;
import com.ject.user.application.port.OpsAlertSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 운영자만 있는 비공개 채널(디스코드 웹훅)로 신고 접수를 알린다 (PM 12/04).
 * 채널에 개인정보를 남기지 않도록 신고자 · 대상 회원 · 신고 입력 내용 · 대화 내용은 보내지 않고,
 * 운영자는 신고 번호로 운영 전용 경로에서 상세를 확인한다.
 */
@Component
public class DiscordOpsAlertSender implements OpsAlertSender {

    private static final Logger log = LoggerFactory.getLogger(DiscordOpsAlertSender.class);

    private static final DateTimeFormatter RECEIVED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String TIME_ZONE_LABEL = "KST";

    private static final Map<String, String> TARGET_LABELS = Map.of(
            "POST", "게시글",
            "MEMBER", "사용자",
            "OFFERED_ITEM", "첨부 아이템",
            "CHAT_ROOM", "채팅");

    private static final Map<String, String> REASON_LABELS = Map.of(
            "SALES_INDUCEMENT", "판매 유도",
            "EXTERNAL_TRADE", "외부 거래 유도",
            "INAPPROPRIATE_CONTENT", "부적절한 내용",
            "FRAUD", "사기",
            "ITEM_PROBLEM", "물품 문제",
            "OTHER", "기타");

    private final RestClient restClient;
    private final OpsAlertProperties properties;
    private final ServiceTime serviceTime;

    public DiscordOpsAlertSender(RestClient opsAlertRestClient, OpsAlertProperties properties,
                                 ServiceTime serviceTime) {
        this.restClient = opsAlertRestClient;
        this.properties = properties;
        this.serviceTime = serviceTime;
        if (!properties.enabled()) {
            log.warn("운영자 채널 웹훅 주소(DISCORD_OPS_WEBHOOK_URL)가 없어 신고 접수를 로그로만 남깁니다.");
        }
    }

    @Override
    public void reportReceived(ReportReceived report) {
        String message = messageOf(report);
        if (!properties.enabled()) {
            log.info("운영자 채널 알림(미전송). {}", message.replace('\n', ' '));
            return;
        }
        try {
            restClient.post()
                    .uri(properties.webhookUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("content", message))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // 예외 메시지 · 스택에 웹훅 주소가 들어가 로그에 비밀값이 남으므로 원인만 요약해 남긴다
            log.error("운영자 채널 신고 알림 전송 실패. 신고는 운영 전용 경로에서 확인해야 한다. reportId={}, 원인={}{}",
                    report.reportId(), e.getClass().getSimpleName(), statusOf(e));
        }
    }

    /**
     * 응답이 온 실패면 상태 코드까지 남긴다. 웹훅 주소가 들어가지 않는 값만 쓴다.
     */
    private String statusOf(RestClientException e) {
        if (e instanceof RestClientResponseException response) {
            return ", status=" + response.getStatusCode().value();
        }
        return "";
    }

    /**
     * 접수 안내 · 대상 종류 · 사유 분류 · 접수 시각 · 신고 번호만 담는다 (PM 12/04).
     * 관리자 페이지가 생기면 신고 번호에 링크를 건다.
     */
    private String messageOf(ReportReceived report) {
        return """
                새 신고가 접수되었습니다
                - 신고 번호: #%d
                - 대상: %s
                - 사유: %s
                - 접수 시각: %s"""
                .formatted(report.reportId(),
                        TARGET_LABELS.getOrDefault(report.targetType(), report.targetType()),
                        REASON_LABELS.getOrDefault(report.reason(), report.reason()),
                        RECEIVED_AT.format(serviceTime.toOffset(report.reportedAt())) + " " + TIME_ZONE_LABEL);
    }
}
