package com.ject.post.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.common.core.time.ServiceTime;
import com.ject.post.application.dto.MyPostPageResult;
import com.ject.post.application.dto.MyPostSummaryResult;
import com.ject.post.application.dto.query.GetMyPostsQuery;
import com.ject.post.application.port.PostChatPort;
import com.ject.post.application.port.PostSummaryReader;
import com.ject.post.domain.domain.PostStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GetMyPostsHandler implements QueryHandler<GetMyPostsQuery, MyPostPageResult> {

    private final PostSummaryReader postSummaryReader;
    private final PostChatPort postChatPort;
    private final ServiceTime serviceTime;

    @Override
    @Transactional(readOnly = true)
    public MyPostPageResult handle(GetMyPostsQuery query) {
        Instant now = serviceTime.now();
        List<PostSummaryReader.Row> rows = postSummaryReader.findByAuthor(
                query.memberId(), PostStatus.valueOf(query.status()), query.cursorId(), query.size() + 1);
        boolean hasNext = rows.size() > query.size();
        List<PostSummaryReader.Row> page = hasNext ? rows.subList(0, query.size()) : rows;

        Map<Long, Integer> chatCounts = postChatPort.requestCounts(
                page.stream().map(PostSummaryReader.Row::id).toList());
        List<MyPostSummaryResult> content = page.stream()
                .map(row -> new MyPostSummaryResult(
                        PostSummaryResults.from(row, query.memberId(), now, serviceTime),
                        chatCounts.getOrDefault(row.id(), 0)))
                .toList();
        Long nextCursorId = hasNext ? page.get(page.size() - 1).id() : null;
        return new MyPostPageResult(content, nextCursorId, hasNext);
    }
}
