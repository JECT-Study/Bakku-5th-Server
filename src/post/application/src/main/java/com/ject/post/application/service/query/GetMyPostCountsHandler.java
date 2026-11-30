package com.ject.post.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.post.application.dto.MyPostCountsResult;
import com.ject.post.application.dto.query.GetMyPostCountsQuery;
import com.ject.post.application.port.PostSummaryReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetMyPostCountsHandler implements QueryHandler<GetMyPostCountsQuery, MyPostCountsResult> {

    private final PostSummaryReader postSummaryReader;

    @Override
    @Transactional(readOnly = true)
    public MyPostCountsResult handle(GetMyPostCountsQuery query) {
        PostSummaryReader.Counts counts = postSummaryReader.countByAuthor(query.memberId());
        return new MyPostCountsResult(counts.available(), counts.reserved(), counts.completed());
    }
}
