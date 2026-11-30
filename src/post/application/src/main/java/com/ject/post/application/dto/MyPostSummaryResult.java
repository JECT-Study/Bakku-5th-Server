package com.ject.post.application.dto;

public record MyPostSummaryResult(
        PostSummaryResult post,
        int chatCount
) {
}
