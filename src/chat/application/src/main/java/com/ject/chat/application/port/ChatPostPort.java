package com.ject.chat.application.port;

import com.ject.chat.application.dto.ChatPostInfo;

import java.util.Collection;
import java.util.List;

/**
 * post BC의 게시글 정보를 조회하는 Port
 */
public interface ChatPostPort {

    /**
     * 여러 게시글을 한 번에 조회한다 (N+1 방지). 삭제된 게시글도 DELETED 상태로 포함되고, 없는 게시글 ID는
     * 결과에서 빠질 수 있다
     */
    List<ChatPostInfo> findAllByIds(Collection<Long> postIds);
}
