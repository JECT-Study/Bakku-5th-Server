package com.ject.user.application.port;

import com.ject.user.domain.domain.WishlistKeyword;

import java.util.List;
import java.util.Optional;

/**
 * 위시리스트 키워드 저장소 출력 포트. 구현은 infrastructure가 담당한다.
 */
public interface WishlistKeywordRepository {

    /**
     * 등록 순서(id 오름차순)로 그 회원의 키워드 전체. 최대 10개라 쪽 나누기를 하지 않는다 (G-05-1).
     */
    List<WishlistKeyword> findAllByMemberId(Long memberId);

    int countByMemberId(Long memberId);

    boolean existsByNormalized(Long memberId, String normalized);

    /**
     * 같은 키워드가 없을 때만 저장한다. 같은 요청이 동시에 와도 한 행만 남는다 (결정 C8).
     *
     * @return 저장한 키워드, 이미 등록한 키워드면 빈 값
     */
    Optional<WishlistKeyword> saveIfAbsent(WishlistKeyword keyword);

    /**
     * @return 지웠으면 true, 그 회원의 키워드가 아니거나 없으면 false
     */
    boolean delete(Long memberId, Long keywordId);
}
