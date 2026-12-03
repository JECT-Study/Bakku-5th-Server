package com.ject.user.infrastructure.persistence.repository;

import com.ject.user.infrastructure.persistence.entity.NoShowRecordJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NoShowRecordJpaRepository extends JpaRepository<NoShowRecordJpaEntity, Long> {

    Optional<NoShowRecordJpaEntity> findByMemberIdAndAppointmentId(Long memberId, Long appointmentId);

    /**
     * @return 넣은 줄 수. 이미 그 약속의 기록이 있으면 0
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            INSERT INTO user_no_show (member_id, appointment_id, confirmed_at, memo, created_at, updated_at)
            VALUES (:memberId, :appointmentId, :confirmedAt, :memo, :confirmedAt, :confirmedAt)
            ON CONFLICT (member_id, appointment_id) DO NOTHING
            """)
    int insertIfAbsent(@Param("memberId") Long memberId, @Param("appointmentId") Long appointmentId,
                       @Param("confirmedAt") Instant confirmedAt, @Param("memo") String memo);

    Optional<NoShowRecordJpaEntity> findByIdAndMemberIdAndCanceledAtIsNull(Long id, Long memberId);

    List<NoShowRecordJpaEntity> findByMemberIdOrderByConfirmedAtDescIdDesc(Long memberId);

    @Query("""
            SELECT COUNT(n) FROM NoShowRecordJpaEntity n
            WHERE n.memberId = :memberId AND n.canceledAt IS NULL AND n.confirmedAt >= :since
            """)
    int countActiveConfirmedSince(@Param("memberId") Long memberId, @Param("since") Instant since);
}
