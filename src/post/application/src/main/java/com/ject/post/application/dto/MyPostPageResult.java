package com.ject.post.application.dto;

import java.util.List;

public record MyPostPageResult(
        List<MyPostSummaryResult> content,
        Long nextCursorId,
        boolean hasNext
) {
}
