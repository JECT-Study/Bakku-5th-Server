package com.ject.user.api.dto.request;

import com.ject.user.api.dto.enums.ReportAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/**
 * 운영 전용 신고 처리 요청.
 *
 * @param action   취한 조치
 * @param memberId 조치할 회원. 신고에 대상 회원이 없을 때(교환글 · 채팅방 신고)만 보낸다
 * @param until    기간 이용 제한이 풀리는 시각. action이 RESTRICTED면 필수
 * @param memo     운영자 메모
 */
public record ResolveReportRequest(

        @Schema(description = "조치", example = "WARNED")
        @NotNull
        ReportAction action,

        @Schema(description = "조치할 회원 id (신고에 대상 회원이 없을 때만)")
        Long memberId,

        @Schema(description = "이용 제한이 풀리는 시각 (RESTRICTED일 때 필수)", example = "2026-12-09T00:00:00+09:00")
        @Future
        OffsetDateTime until,

        @Schema(description = "운영자 메모")
        @Size(max = 300)
        String memo) {
}
