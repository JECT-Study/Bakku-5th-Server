package com.ject.exchange.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.exchange.application.dto.dto.ManualCompletionCandidateResult;
import lombok.Builder;

import java.util.List;

/**
 * 게시글 작성자가 조회하는 수동 완료 후보 목록 (G-02-3)
 */
public record GetManualCompletionCandidatesQuery(
        Long postId,
        Long viewerId
) implements Query<List<ManualCompletionCandidateResult>> {

    @Builder
    public GetManualCompletionCandidatesQuery {
    }
}
