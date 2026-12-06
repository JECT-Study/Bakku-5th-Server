package com.ject.user.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.response.ApiResponse;
import com.ject.user.api.dto.response.OpsAccessLogsResponse;
import com.ject.user.application.service.OpsAccessLogService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영자가 열람 기록을 보는 경로. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 * DB를 직접 보지 않고 운영 경로에서 확인하도록 둔다. 이 조회도 열람 기록에 남는다.
 */
@Hidden
@RestController
@RequestMapping("/api/ops/access-logs")
public class OpsAccessLogController {

    private static final int DEFAULT_SIZE = 20;

    private final OpsAccessLogService opsAccessLogService;
    private final ServiceTime serviceTime;

    public OpsAccessLogController(OpsAccessLogService opsAccessLogService, ServiceTime serviceTime) {
        this.opsAccessLogService = opsAccessLogService;
        this.serviceTime = serviceTime;
    }

    /**
     * 열람 기록. 최근 기록부터 본다.
     *
     * @param actor 이 운영자의 기록만, 비우면 전체
     */
    @GetMapping
    public ApiResponse<OpsAccessLogsResponse> getAccessLogs(
            @RequestParam(value = "actor", required = false) String actor,
            @RequestParam(value = "cursor", required = false) Long cursor,
            @RequestParam(value = "size", required = false) Integer size) {
        return ApiResponse.success(OpsAccessLogsResponse.from(
                opsAccessLogService.getAccesses(actor, cursor, size == null ? DEFAULT_SIZE : size), serviceTime));
    }
}
