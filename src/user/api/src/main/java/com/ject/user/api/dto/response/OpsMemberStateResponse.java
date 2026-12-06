package com.ject.user.api.dto.response;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.OpsMemberState;

import java.time.Instant;
import java.time.OffsetDateTime;

/**
 * 운영자가 보는 회원 상태 응답 (운영 전용).
 *
 * @param status          ACTIVE · RESTRICTED · BANNED · WITHDRAWN
 * @param restrictedUntil 기간 이용 제한이 풀리는 시각, 제한 중이 아니면 null
 * @param warningCount    누적 경고 횟수. 2회면 7일 제한, 3회면 영구 정지 판단에 쓴다 (A-03-1)
 */
public record OpsMemberStateResponse(Long memberId, String status, OffsetDateTime restrictedUntil, int warningCount,
                                     NoShow noShow, int completedCount, int mannerScore, OffsetDateTime createdAt) {

    /**
     * @param pendingCount 상대가 지목했지만 운영자가 아직 판단하지 않은 수
     */
    public record NoShow(int confirmedCount, int pendingCount) {
    }

    public static OpsMemberStateResponse from(OpsMemberState state, ServiceTime serviceTime) {
        return new OpsMemberStateResponse(state.memberId(), state.status(),
                toOffset(serviceTime, state.restrictedUntil()), state.warningCount(),
                new NoShow(state.noShow().confirmedCount(), state.noShow().pendingCount()),
                state.completedCount(), state.mannerScore(), toOffset(serviceTime, state.createdAt()));
    }

    private static OffsetDateTime toOffset(ServiceTime serviceTime, Instant instant) {
        return instant == null ? null : serviceTime.toOffset(instant);
    }
}
