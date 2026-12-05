package com.ject.chat.application.query;

import com.ject.chat.application.dto.PostChatRequestCount;

import java.util.Collection;
import java.util.List;

/**
 * 여러 게시글의 활성 채팅 요청 수를 한 번에 조회하는 application 공개 계약. post BC가 내 게시글 목록의 각
 * 카드에 진행 중 채팅 수를 표시할 때 사용한다 (#253).
 */
public interface PostChatRequestCountQuery {

    /**
     * 입력한 모든 {@code postId}의 활성 요청 수를 입력의 첫 등장 순서로 반환한다. 중복 {@code postId}는 한 번만
     * 반환하고, 활성 요청이 없는 게시글도 {@code requestCount=0}으로 포함한다. 빈 입력은 빈 목록을 반환하며 집계
     * 쿼리를 실행하지 않는다. 상태 변경, 잠금, HTTP API 변경은 없다.
     *
     * @param postIds 조회할 게시글 ID 목록. null이거나 null 원소를 포함할 수 없다
     * @return 입력의 첫 등장 순서를 보존한, 게시글별 활성 요청 수
     * @throws IllegalArgumentException {@code postIds}가 null이거나 null 원소를 포함할 때
     */
    List<PostChatRequestCount> getRequestCounts(Collection<Long> postIds);
}
