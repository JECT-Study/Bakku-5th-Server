package com.ject.post.application.dto;

public record MyPostCountsResult(
        long available,
        long reserved,
        long completed
) {
}
