package com.ject.post.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.post.application.dto.MyPostCountsResult;

public record GetMyPostCountsQuery(Long memberId) implements Query<MyPostCountsResult> {
}
