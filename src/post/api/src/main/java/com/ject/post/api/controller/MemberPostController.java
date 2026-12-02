package com.ject.post.api.controller;

import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.common.web.response.ApiResponse;
import com.ject.post.api.controller.api.MemberPostApi;
import com.ject.post.api.dto.enums.MyPostStatus;
import com.ject.post.api.dto.response.CursorPageResponse;
import com.ject.post.api.dto.response.MyPostCountsResponse;
import com.ject.post.api.dto.response.MyPostSummaryResponse;
import com.ject.post.api.dto.response.PostSummaryResponse;
import com.ject.post.application.dto.MyPostPageResult;
import com.ject.post.application.dto.PostPageResult;
import com.ject.post.application.dto.query.GetMemberPostsQuery;
import com.ject.post.application.dto.query.GetMyPostCountsQuery;
import com.ject.post.application.dto.query.GetMyPostsQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class MemberPostController implements MemberPostApi {

    private final QueryBus queryBus;
    private final ImageUrlResolver imageUrlResolver;

    @Override
    public ApiResponse<CursorPageResponse<MyPostSummaryResponse>> getMyPosts(Long memberId, MyPostStatus status,
                                                                             String cursor, Integer size) {
        MyPostPageResult result = queryBus.send(
                new GetMyPostsQuery(memberId, status.name(), PostCursor.decode(cursor), size));
        List<MyPostSummaryResponse> content = result.content().stream()
                .map(card -> MyPostSummaryResponse.from(card, imageUrlResolver))
                .toList();
        return ApiResponse.success(
                new CursorPageResponse<>(content, PostCursor.encode(result.nextCursorId()), result.hasNext()));
    }

    @Override
    public ApiResponse<MyPostCountsResponse> getMyPostCounts(Long memberId) {
        return ApiResponse.success(MyPostCountsResponse.from(queryBus.send(new GetMyPostCountsQuery(memberId))));
    }

    @Override
    public ApiResponse<CursorPageResponse<PostSummaryResponse>> getMemberPosts(Long viewerId, Long memberId,
                                                                               String cursor, Integer size) {
        PostPageResult result = queryBus.send(
                new GetMemberPostsQuery(viewerId, memberId, PostCursor.decode(cursor), size));
        List<PostSummaryResponse> content = result.content().stream()
                .map(summary -> PostSummaryResponse.from(summary, imageUrlResolver))
                .toList();
        return ApiResponse.success(
                new CursorPageResponse<>(content, PostCursor.encode(result.nextCursorId()), result.hasNext()));
    }
}
