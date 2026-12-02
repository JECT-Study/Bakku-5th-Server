package com.ject.chat.application.service;

import com.ject.chat.application.dto.PostChatRequestCount;
import com.ject.chat.application.port.ChatRequestCountReader;
import com.ject.chat.application.query.PostChatRequestCountQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostChatRequestCountQueryService implements PostChatRequestCountQuery {

    private final ChatRequestCountReader chatRequestCountReader;

    @Override
    @Transactional(readOnly = true)
    public List<PostChatRequestCount> getRequestCounts(Collection<Long> postIds) {
        if (postIds == null) {
            throw new IllegalArgumentException("postIds는 null일 수 없습니다.");
        }
        Set<Long> uniquePostIds = new LinkedHashSet<>();
        for (Long postId : postIds) {
            if (postId == null) {
                throw new IllegalArgumentException("postIds는 null 원소를 포함할 수 없습니다.");
            }
            uniquePostIds.add(postId);
        }
        if (uniquePostIds.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> activeRequestCountByPostId = new HashMap<>();
        for (ChatRequestCountReader.Row row : chatRequestCountReader.countActiveRequestsByPostIds(uniquePostIds)) {
            Long previous = activeRequestCountByPostId.putIfAbsent(row.postId(), row.activeRequestCount());
            if (previous != null) {
                throw new IllegalStateException("게시글 " + row.postId() + "의 집계 행이 중복으로 반환되었습니다.");
            }
        }

        return uniquePostIds.stream()
                .map(postId -> new PostChatRequestCount(
                        postId,
                        Math.toIntExact(activeRequestCountByPostId.getOrDefault(postId, 0L))))
                .toList();
    }
}
