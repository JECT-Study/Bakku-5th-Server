package com.ject.user.api.controller;

import com.ject.common.web.response.ApiResponse;
import com.ject.common.core.time.ServiceTime;
import com.ject.user.api.dto.request.ResolveReportRequest;
import com.ject.user.api.dto.response.OpsReportsResponse;
import com.ject.user.application.dto.ResolveReportCommand;
import com.ject.user.application.service.ReportOpsService;
import com.ject.user.api.dto.enums.ReportStatus;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영자가 신고를 보고 처리하는 경로. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 * X-Ops-Key 헤더로만 부를 수 있고({@link com.ject.user.api.auth.OpsAuthenticationFilter}), 문서에는 내보내지 않는다.
 */
@Hidden
@RestController
@RequestMapping("/api/ops/reports")
public class OpsReportController {

    private static final int DEFAULT_SIZE = 20;

    private final ReportOpsService reportOpsService;
    private final ServiceTime serviceTime;

    public OpsReportController(ReportOpsService reportOpsService, ServiceTime serviceTime) {
        this.reportOpsService = reportOpsService;
        this.serviceTime = serviceTime;
    }

    /**
     * 신고 목록. 처리할 신고부터 보도록 오래된 순이다.
     */
    @GetMapping
    public ApiResponse<OpsReportsResponse> getReports(
            @RequestParam(value = "status", required = false) ReportStatus status,
            @RequestParam(value = "cursor", required = false) Long cursor,
            @RequestParam(value = "size", required = false) Integer size) {
        return ApiResponse.success(OpsReportsResponse.from(
                reportOpsService.getReports(status == null ? null : status.name(), cursor,
                        size == null ? DEFAULT_SIZE : size), serviceTime));
    }

    /**
     * 신고를 처리한다. 조치를 기록하고, 회원 조치가 필요하면 함께 실행한다.
     */
    @PostMapping("/{reportId}/resolution")
    public ApiResponse<Void> resolve(@PathVariable("reportId") Long reportId,
                                     @Valid @RequestBody ResolveReportRequest request) {
        reportOpsService.resolve(new ResolveReportCommand(reportId, request.action().name(), request.memberId(),
                request.until() == null ? null : request.until().toInstant(), request.memo()));
        return ApiResponse.success(null);
    }
}
