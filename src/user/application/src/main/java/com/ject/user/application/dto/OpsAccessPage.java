package com.ject.user.application.dto;

import java.time.Instant;
import java.util.List;

/**
 * 운영 전용 경로 열람 기록 목록. 최근 기록부터 담는다 (PM 12/04 "누가 언제 처리했는지").
 *
 * @param nextCursor 다음 쪽 조회에 넣을 기록 id, 더 없으면 null
 */
public record OpsAccessPage(List<OpsAccessItem> accesses, Long nextCursor, boolean hasNext) {

    /**
     * @param actor 호출한 운영자. 공용 키로 들어와 식별할 수 없었으면 "공용"이다
     * @param query 질의 문자열, 없으면 null
     */
    public record OpsAccessItem(Long accessId, String actor, String method, String path, String query, int status,
                                Instant requestedAt) {
    }
}
