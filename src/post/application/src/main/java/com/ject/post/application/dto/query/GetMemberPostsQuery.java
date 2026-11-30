package com.ject.post.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.post.application.dto.PostPageResult;

public record GetMemberPostsQuery(
        Long viewerId,
        Long memberId,
        Long cursorId,
        int size
) implements Query<PostPageResult> {
}
