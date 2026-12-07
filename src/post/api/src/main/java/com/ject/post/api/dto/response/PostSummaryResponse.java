package com.ject.post.api.dto.response;

import com.ject.common.web.image.ImageUrlResolver;
import com.ject.post.api.dto.enums.PostStatus;
import com.ject.post.application.dto.PostSummaryResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

@Schema(description = "게시글 목록 항목")
public record PostSummaryResponse(
        @Schema(description = "게시글 ID", example = "10")
        Long id,

        @Schema(description = "대표 사진 URL", example = "https://{api}/api/v1/images/post/10/8f14e45f.jpg")
        String thumbnailUrl,

        @Schema(description = "제품명", example = "치이카와 하치와레 가챠 키링")
        String title,

        @Schema(description = "저장한 주소 원문. 새 글은 지번 주소, 이전 글은 시/도 + 구 + 동. 카드에는 구 + 동만 잘라 보여준다",
                example = "서울특별시 마포구 동교동 165-8")
        String regionName,

        @Schema(description = "게시글 상태. 홈 목록은 AVAILABLE만", example = "AVAILABLE")
        PostStatus status,

        @Schema(description = "교환 가능이고 종료 시각 전이면 true", example = "true")
        boolean nowExchange,

        @Schema(description = "지금 교환 종료 시각. 일반 교환이면 null", example = "2026-11-02T15:30:00+09:00")
        OffsetDateTime nowExchangeEndsAt,

        @Schema(description = "원하는 제품. null이면 '아무거나 상관없어요'", example = "치이카와 가챠 키링 (하치와레, 모몽가 제외)")
        String wantedItem,

        @Schema(description = "내 글 여부", example = "false")
        boolean isMine,

        @Schema(description = "작성 시각", example = "2026-11-02T14:30:00+09:00")
        OffsetDateTime createdAt
) {

    public static PostSummaryResponse from(PostSummaryResult result, ImageUrlResolver imageUrlResolver) {
        return new PostSummaryResponse(
                result.id(),
                result.thumbnailKey() == null ? null : imageUrlResolver.resolve(result.thumbnailKey()),
                result.title(),
                result.regionName(),
                PostStatus.valueOf(result.status()),
                result.nowExchange(),
                result.nowExchangeEndsAt(),
                result.wantedItem(),
                result.isMine(),
                result.createdAt());
    }
}
