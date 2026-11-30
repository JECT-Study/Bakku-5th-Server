package com.ject.post.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.post.application.dto.MyPostPageResult;

public record GetMyPostsQuery(
        Long memberId,
        String status,
        Long cursorId,
        int size
) implements Query<MyPostPageResult> {
}
