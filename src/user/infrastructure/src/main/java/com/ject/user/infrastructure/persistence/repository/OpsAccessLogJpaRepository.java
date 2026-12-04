package com.ject.user.infrastructure.persistence.repository;

import com.ject.user.infrastructure.persistence.entity.OpsAccessLogJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OpsAccessLogJpaRepository extends JpaRepository<OpsAccessLogJpaEntity, Long> {

    /**
     * 운영자가 볼 열람 기록. 최근 기록부터 본다. actor가 null이면 전체, cursorId가 null이면 처음부터.
     */
    @Query("""
            SELECT a FROM OpsAccessLogJpaEntity a
            WHERE (:actor IS NULL OR a.actor = :actor)
              AND (:cursorId IS NULL OR a.id < :cursorId)
            ORDER BY a.id DESC
            """)
    List<OpsAccessLogJpaEntity> findPage(@Param("actor") String actor,
                                         @Param("cursorId") Long cursorId,
                                         Limit limit);
}
