package com.ject.exchange.application.contract;

import java.time.Instant;

/**
 * 게시글 정리(운영자 삭제 등)가 호출하는 게시글 단위 약속 시스템 취소 계약. 게시글 ID 하나로 그 글이 대상 글 또는
 * 약속이 고른 첨부 글로 연결된 진행 중(PROPOSED·CONFIRMED) 약속만 동시성 안전하게 취소한다. 연결된 진행 약속이
 * 없거나 이미 끝났으면 성공으로 끝나는 멱등 계약이다. 호출과 실제 게시글 삭제 API 연결은 이 계약의 책임이 아니다
 * (#245)
 */
public interface PostCleanupAppointmentCancelCommand {

    /**
     * 게시글 정리 시점의 진행 중 약속을 시스템 사유로 취소한다
     *
     * @param postId     정리된 게시글 ID. null이 아님을 전제한다
     * @param canceledAt 취소 확정 시각
     */
    void cancel(Long postId, Instant canceledAt);
}
