package com.ject.exchange.infrastructure.jpa;

import com.ject.exchange.infrastructure.entity.OfferedItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OfferedItemEntityRepository extends JpaRepository<OfferedItemEntity, Long> {
    List<OfferedItemEntity> findByExchangeIdOrderBySortOrder(Long exchangeId);

    /**
     * 주어진 글을 첨부(sourcePostId)로 쓴 교환 ID (중복 없음, chat 타임라인 역조회, #204)
     */
    @Query("select distinct o.exchange.id from OfferedItemEntity o where o.sourcePostId in :sourcePostIds")
    List<Long> findDistinctExchangeIdBySourcePostIdIn(@Param("sourcePostIds") Collection<Long> sourcePostIds);

    /**
     * 주어진 교환들의 첨부 제품을 순서대로 모두 조회한다. 교환 내역 목록이 페이지 전체를 한 번에 조립하는 데 쓴다 (G-04-1, AC-8)
     */
    List<OfferedItemEntity> findByExchange_IdInOrderBySortOrderAsc(Collection<Long> exchangeIds);
}
