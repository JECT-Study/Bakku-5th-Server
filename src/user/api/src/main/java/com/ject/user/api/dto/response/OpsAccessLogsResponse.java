package com.ject.user.api.dto.response;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.OpsAccessPage;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 운영 전용 경로 열람 기록 응답 (운영 전용). 최근 기록부터 담는다.
 *
 * @param nextCursor 다음 쪽 조회에 넣을 기록 id, 더 없으면 null
 */
public record OpsAccessLogsResponse(List<OpsAccessLog> accesses, Long nextCursor, boolean hasNext) {

    /**
     * @param actor 호출한 운영자. 공용 키로 들어와 식별할 수 없었으면 "공용"이다
     */
    public record OpsAccessLog(Long accessId, String actor, String method, String path, String query, int status,
                               OffsetDateTime requestedAt) {
    }

    public static OpsAccessLogsResponse from(OpsAccessPage page, ServiceTime serviceTime) {
        List<OpsAccessLog> accesses = page.accesses().stream()
                .map(access -> new OpsAccessLog(access.accessId(), access.actor(), access.method(), access.path(),
                        access.query(), access.status(), serviceTime.toOffset(access.requestedAt())))
                .toList();
        return new OpsAccessLogsResponse(accesses, page.nextCursor(), page.hasNext());
    }
}
