package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.post.application.contract.PostBrief;
import com.ject.post.application.contract.PostLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * post BC의 게시글 요약 계약을 CH-1 목록에 필요한 형태로 조회한다
 */
@Component
@RequiredArgsConstructor
public class ChatPostAdapter implements ChatPostPort {

    private final PostLookup postLookup;

    @Override
    public List<ChatPostInfo> findAllByIds(Collection<Long> postIds) {
        if (postIds.isEmpty()) {
            return List.of();
        }
        return postLookup.findAllByIds(List.copyOf(postIds)).stream()
                .map(ChatPostAdapter::toChatPostInfo)
                .toList();
    }

    private static ChatPostInfo toChatPostInfo(PostBrief brief) {
        return new ChatPostInfo(brief.id(), brief.authorId(), statusOf(brief), brief.title(), brief.thumbnailKey());
    }

    /**
     * 모르는 상태를 임의 상태로 보면 배지·필터 판정이 틀어지므로 실패시킨다
     */
    private static ChatPostStatus statusOf(PostBrief brief) {
        return Arrays.stream(ChatPostStatus.values())
                .filter(status -> status.name().equals(brief.status()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "알 수 없는 게시글 상태입니다. postId=" + brief.id() + " status=" + brief.status()));
    }
}
