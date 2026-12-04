package com.ject.chat.application.port;

import java.util.Collection;
import java.util.List;

/**
 * 게시글별 활성 채팅 요청 수 집계 행을 읽는 내부 Port (#253). {@code REQUESTER} 참여자의 {@code leftAt}이
 * null인 방만 센다.
 */
public interface ChatRequestCountReader {

    /**
     * 입력한 게시글 ID 전체를 단일 집계 쿼리({@code postId IN (...)}, {@code GROUP BY postId})로 조회한다.
     * 활성 요청이 없는 게시글은 결과 행 자체에 포함하지 않는다. 누락된 게시글의 0건 보완은 호출자(application
     * service)의 책임이다.
     *
     * @param postIds 집계할 고유 게시글 ID. 비어 있지 않음을 전제한다
     * @return 활성 요청이 1건 이상 있는 게시글의 집계 행
     */
    List<Row> countActiveRequestsByPostIds(Collection<Long> postIds);

    /**
     * 게시글 하나의 활성 요청 집계 행
     *
     * @param postId             게시글 ID
     * @param activeRequestCount 해당 게시글의 활성 요청 수. 1 이상이다
     */
    record Row(Long postId, long activeRequestCount) {
    }
}
