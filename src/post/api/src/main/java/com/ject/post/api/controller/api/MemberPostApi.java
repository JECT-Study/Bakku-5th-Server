package com.ject.post.api.controller.api;

import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.response.ApiResponse;
import com.ject.post.api.dto.enums.MyPostStatus;
import com.ject.post.api.dto.response.CursorPageResponse;
import com.ject.post.api.dto.response.MyPostCountsResponse;
import com.ject.post.api.dto.response.MyPostSummaryResponse;
import com.ject.post.api.dto.response.PostSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Member Post", description = "내 게시글 · 게시자 게시글 목록")
@RequestMapping("/api/v1/members")
public interface MemberPostApi {

    @Operation(summary = "PO-13 내 게시글 목록", description = "내 게시글을 교환 가능 · 예약중 · 교환 완료 탭으로 나눠 최신순으로 보여줍니다. 삭제한 게시글은 나오지 않습니다.")
    @GetMapping("/me/posts")
    ApiResponse<CursorPageResponse<MyPostSummaryResponse>> getMyPosts(
            @LoginMember Long memberId,
            @Parameter(description = "탭. 기본 AVAILABLE")
            @RequestParam(value = "status", defaultValue = "AVAILABLE") MyPostStatus status,
            @Parameter(description = "이전 응답의 nextCursor. 첫 요청은 생략")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~50, 기본 20")
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(50) Integer size);

    @Operation(summary = "PO-13 내 게시글 탭별 개수", description = "내 게시글의 교환 가능 · 예약중 · 교환 완료 개수를 보여줍니다.")
    @GetMapping("/me/posts/counts")
    ApiResponse<MyPostCountsResponse> getMyPostCounts(@LoginMember Long memberId);

    @Operation(summary = "PO-14 게시자 게시글 목록", description = "게시자 프로필에서 그 회원의 교환 가능 게시글을 최신순으로 보여줍니다. 차단 관계면 볼 수 없습니다.")
    @GetMapping("/{memberId}/posts")
    ApiResponse<CursorPageResponse<PostSummaryResponse>> getMemberPosts(
            @LoginMember Long viewerId,
            @Parameter(description = "게시자 회원 ID", example = "7")
            @PathVariable("memberId") Long memberId,
            @Parameter(description = "이전 응답의 nextCursor. 첫 요청은 생략")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~50, 기본 20")
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(50) Integer size);
}
