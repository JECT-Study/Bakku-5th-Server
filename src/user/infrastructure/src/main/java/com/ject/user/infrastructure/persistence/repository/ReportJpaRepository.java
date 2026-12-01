package com.ject.user.infrastructure.persistence.repository;

import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.infrastructure.persistence.entity.ReportJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReportJpaRepository extends JpaRepository<ReportJpaEntity, Long> {

    /**
     * @return 새 신고 id. 이미 신고했으면 empty
     */
    @Query(nativeQuery = true, value = """
            INSERT INTO user_report (reporter_id, target_type, target_id, reason, detail, reported_member_id,
                                     reported_at, created_at, updated_at)
            VALUES (:reporterId, :targetType, :targetId, :reason, :detail, :reportedMemberId,
                    :reportedAt, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (reporter_id, target_type, target_id) DO NOTHING
            RETURNING id
            """)
    Optional<Long> insertIfAbsent(@Param("reporterId") Long reporterId, @Param("targetType") String targetType,
                                  @Param("targetId") Long targetId, @Param("reason") String reason,
                                  @Param("detail") String detail, @Param("reportedMemberId") Long reportedMemberId,
                                  @Param("reportedAt") Instant reportedAt);

    /**
     * 운영자가 볼 신고 목록. 오래된 신고부터 본다. status가 null이면 전체, cursorId가 null이면 처음부터.
     */
    @Query("""
            SELECT r FROM ReportJpaEntity r
            WHERE (:status IS NULL OR r.status = :status)
              AND (:cursorId IS NULL OR r.id > :cursorId)
            ORDER BY r.id ASC
            """)
    List<ReportJpaEntity> findPage(@Param("status") ReportStatus status,
                                   @Param("cursorId") Long cursorId, Limit limit);

    /**
     * 누적 경고 횟수 (A-03-1).
     */
    @Query("""
            SELECT count(r) FROM ReportJpaEntity r
            WHERE r.reportedMemberId = :memberId
              AND r.action = com.ject.user.domain.domain.ReportAction.WARNED
            """)
    long countWarnings(@Param("memberId") Long memberId);
}
