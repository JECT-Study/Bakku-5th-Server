package com.ject.post.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.common.core.time.ServiceTime;
import com.ject.post.application.dto.PostPageResult;
import com.ject.post.application.dto.PostSummaryResult;
import com.ject.post.application.dto.query.GetMemberPostsQuery;
import com.ject.post.application.port.BlockRelationPort;
import com.ject.post.application.port.PostSummaryReader;
import com.ject.post.domain.domain.PostStatus;
import com.ject.post.domain.exception.MemberPostsBlockedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GetMemberPostsHandler implements QueryHandler<GetMemberPostsQuery, PostPageResult> {

    private final PostSummaryReader postSummaryReader;
    private final BlockRelationPort blockRelationPort;
    private final ServiceTime serviceTime;

    @Override
    @Transactional(readOnly = true)
    public PostPageResult handle(GetMemberPostsQuery query) {
        if (!query.viewerId().equals(query.memberId())
                && blockRelationPort.isBlocked(query.viewerId(), query.memberId())) {
            throw new MemberPostsBlockedException(query.memberId());
        }
        Instant now = serviceTime.now();
        List<PostSummaryReader.Row> rows = postSummaryReader.findByAuthor(
                query.memberId(), PostStatus.AVAILABLE, query.cursorId(), query.size() + 1);
        boolean hasNext = rows.size() > query.size();
        List<PostSummaryReader.Row> page = hasNext ? rows.subList(0, query.size()) : rows;

        List<PostSummaryResult> content = page.stream()
                .map(row -> PostSummaryResults.from(row, query.viewerId(), now, serviceTime))
                .toList();
        Long nextCursorId = hasNext ? page.get(page.size() - 1).id() : null;
        return new PostPageResult(content, nextCursorId, hasNext);
    }
}
