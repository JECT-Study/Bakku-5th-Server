package com.ject.exchange.infrastructure.jpa;

import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.infrastructure.entity.ExchangeEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ExchangeEntityRepository extends JpaRepository<ExchangeEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExchangeEntity e where e.id = :id")
    Optional<ExchangeEntity> findWithLockById(@Param("id") Long id);

    // 엔티티를 영속성 컨텍스트에 올리지 않도록 값만 읽는다. 그래야 잠금 뒤 교환을 처음 읽을 때 최신 행이 보인다
    @Query("select e.postId from ExchangeEntity e where e.id = :id")
    Optional<Long> findPostIdById(@Param("id") Long id);

    boolean existsByPostIdAndStatusAndIdNot(Long postId, ExchangeStatus status, Long excludedId);

    List<ExchangeEntity> findByPostIdAndStatusOrderByCreatedAtAscIdAsc(Long postId, ExchangeStatus status);

    /**
     * 조회자가 참여자인 완료 교환 후보 첫 페이지: [0]=교환 ID, [1]=completedAt. resolvedAt(completedAt)
     * 내림차순, 동률은 교환 ID 내림차순이며 pageable의 LIMIT(size + 1)만 가져온다 (G-04-1, AC-1, AC-6, AC-8)
     */
    @Query("select e.id, e.completedAt from ExchangeEntity e " +
            "where (e.requestUserId = :viewerId or e.ownerId = :viewerId) and e.status = :status " +
            "order by e.completedAt desc, e.id desc")
    List<Object[]> findCompletedCandidateRows(@Param("viewerId") Long viewerId, @Param("status") ExchangeStatus status,
                                              Pageable pageable);

    /**
     * 위와 같지만 keyset cursor보다 뒤(정렬 기준 다음)인 후보만 가져온다 (G-04-1, AC-6)
     */
    @Query("select e.id, e.completedAt from ExchangeEntity e " +
            "where (e.requestUserId = :viewerId or e.ownerId = :viewerId) and e.status = :status " +
            "and (e.completedAt < :cursorResolvedAt " +
            "     or (e.completedAt = :cursorResolvedAt and e.id < :cursorExchangeId)) " +
            "order by e.completedAt desc, e.id desc")
    List<Object[]> findCompletedCandidateRowsAfterCursor(@Param("viewerId") Long viewerId,
                                                         @Param("status") ExchangeStatus status,
                                                         @Param("cursorResolvedAt") Instant cursorResolvedAt,
                                                         @Param("cursorExchangeId") Long cursorExchangeId,
                                                         Pageable pageable);
}
