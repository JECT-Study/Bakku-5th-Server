package com.ject.post.api.dto.response;

import com.ject.post.application.dto.MyPostCountsResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 게시글 탭별 개수")
public record MyPostCountsResponse(
        @Schema(description = "교환 가능", example = "3")
        long available,

        @Schema(description = "예약중", example = "1")
        long reserved,

        @Schema(description = "교환 완료", example = "5")
        long completed
) {

    public static MyPostCountsResponse from(MyPostCountsResult result) {
        return new MyPostCountsResponse(result.available(), result.reserved(), result.completed());
    }
}
