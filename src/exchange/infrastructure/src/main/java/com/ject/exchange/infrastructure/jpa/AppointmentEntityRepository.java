package com.ject.exchange.infrastructure.jpa;

import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.NoShowAppointment;
import com.ject.exchange.infrastructure.entity.AppointmentEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentEntityRepository extends JpaRepository<AppointmentEntity, Long> {

    List<AppointmentEntity> findByExchangeIdOrderById(Long exchangeId);

    // 약속 제안 자동 만료(E-10-1, #261): 스케줄러가 아직 처리하지 않은 PROPOSED도 만료 시각 이상이면 제외한다 (AC-7, AC-10, B-1)
    @Query("""
            select count(a) > 0
            from AppointmentEntity a, ExchangeEntity e
            where a.exchangeId = e.id
              and e.postId = :postId
              and e.id <> :excludedExchangeId
              and a.status = :status
              and a.expiresAt > :now
            """)
    boolean existsByPostAndStatus(@Param("postId") Long postId,
                                  @Param("excludedExchangeId") Long excludedExchangeId,
                                  @Param("status") AppointmentStatus status,
                                  @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AppointmentEntity a where a.id = :id")
    Optional<AppointmentEntity> findWithLockById(@Param("id") Long id);

    @Query("""
            select e.postId
            from AppointmentEntity a, ExchangeEntity e
            where a.id = :appointmentId
              and a.exchangeId = e.id
            """)
    Optional<Long> findExchangePostIdByAppointmentId(@Param("appointmentId") Long appointmentId);

    @Query("""
            select o.sourcePostId
            from AppointmentItemEntity ai, OfferedItemEntity o
            where ai.appointment.id = :appointmentId
              and ai.offeredItemId = o.id
              and o.sourcePostId is not null
            order by ai.sortOrder
            """)
    List<Long> findChosenSourcePostIdsByAppointmentId(@Param("appointmentId") Long appointmentId);

    @Query("""
            select distinct e.postId
            from AppointmentEntity a, ExchangeEntity e
            where a.exchangeId = e.id
              and e.id <> :excludedExchangeId
              and a.status = :status
              and e.postId in :postIds
            """)
    List<Long> findBoundExchangePostIds(@Param("postIds") Collection<Long> postIds,
                                        @Param("status") AppointmentStatus status,
                                        @Param("excludedExchangeId") Long excludedExchangeId);

    @Query("""
            select distinct o.sourcePostId
            from AppointmentEntity a, AppointmentItemEntity ai, OfferedItemEntity o
            where ai.appointment.id = a.id
              and ai.offeredItemId = o.id
              and a.exchangeId <> :excludedExchangeId
              and a.status = :status
              and o.sourcePostId in :postIds
            """)
    List<Long> findBoundChosenSourcePostIds(@Param("postIds") Collection<Long> postIds,
                                            @Param("status") AppointmentStatus status,
                                            @Param("excludedExchangeId") Long excludedExchangeId);

    // 약속 제안 자동 만료(E-10-1, #261): 스케줄러가 아직 처리하지 않은 PROPOSED도 만료 시각 이상이면 제외한다 (AC-7, AC-10, B-1)
    @Query("""
            select distinct a.id
            from AppointmentEntity a, ExchangeEntity e
            where a.exchangeId = e.id
              and e.id <> :excludedExchangeId
              and a.status = :status
              and a.expiresAt > :now
              and e.postId in :postIds
            """)
    List<Long> findIdsByExchangePostAndStatus(@Param("postIds") Collection<Long> postIds,
                                              @Param("excludedExchangeId") Long excludedExchangeId,
                                              @Param("status") AppointmentStatus status,
                                              @Param("now") Instant now);

    // 약속 제안 자동 만료(E-10-1, #261): 스케줄러가 아직 처리하지 않은 PROPOSED도 만료 시각 이상이면 제외한다 (AC-7, AC-10, B-1)
    @Query("""
            select distinct a.id
            from AppointmentEntity a, AppointmentItemEntity ai, OfferedItemEntity o
            where ai.appointment.id = a.id
              and ai.offeredItemId = o.id
              and a.exchangeId <> :excludedExchangeId
              and a.status = :status
              and a.expiresAt > :now
              and o.sourcePostId in :postIds
            """)
    List<Long> findIdsByChosenSourcePostAndStatus(@Param("postIds") Collection<Long> postIds,
                                                  @Param("excludedExchangeId") Long excludedExchangeId,
                                                  @Param("status") AppointmentStatus status,
                                                  @Param("now") Instant now);

    @Query("""
            select count(a)
            from AppointmentEntity a
            where (a.proposerUserId = :memberId or a.receiverUserId = :memberId)
              and a.status = :status
            """)
    long countByParticipantAndStatus(@Param("memberId") Long memberId, @Param("status") AppointmentStatus status);

    @Query("""
            select a.id
            from AppointmentEntity a
            where (a.proposerUserId = :memberId or a.receiverUserId = :memberId)
              and a.status in :statuses
            order by a.id
            """)
    List<Long> findIdsByMemberIdAndStatuses(@Param("memberId") Long memberId,
                                            @Param("statuses") Collection<AppointmentStatus> statuses);

    // CH-7(#183): 나가기 재판정 전 최신 CONFIRMED 약속 ID만 스칼라로 읽어 영속성 컨텍스트에 올리지 않는다
    @Query("""
            select a.id
            from AppointmentEntity a
            where a.exchangeId = :exchangeId
              and a.status = :status
            """)
    Optional<Long> findIdByExchangeIdAndStatus(@Param("exchangeId") Long exchangeId,
                                               @Param("status") AppointmentStatus status);

    // 게시글 정리 취소(#245): 대상 글 쪽 후보 약속 ID만 스칼라로 읽는다
    @Query("""
            select distinct a.id
            from AppointmentEntity a, ExchangeEntity e
            where a.exchangeId = e.id
              and e.postId = :postId
              and a.status in :statuses
            """)
    List<Long> findIdsByExchangePostIdAndStatuses(@Param("postId") Long postId,
                                                   @Param("statuses") Collection<AppointmentStatus> statuses);

    // 게시글 정리 취소(#245): 고른 첨부 글 쪽 후보 약속 ID만 스칼라로 읽는다
    @Query("""
            select distinct a.id
            from AppointmentEntity a, AppointmentItemEntity ai, OfferedItemEntity o
            where ai.appointment.id = a.id
              and ai.offeredItemId = o.id
              and o.sourcePostId = :postId
              and a.status in :statuses
            """)
    List<Long> findIdsByChosenSourcePostIdAndStatuses(@Param("postId") Long postId,
                                                       @Param("statuses") Collection<AppointmentStatus> statuses);

    // 자동 완료 후보(#249): CONFIRMED만 대상으로, SCHEDULED는 scheduledAt, NOW는 confirmedAt이 기준 시각(deadline,
    // 즉 now - 자동 완료 총 지연) 이전이면 후보다. 엔티티를 올리지 않는 스칼라 조회로 잠금 전에 쓴다
    @Query("""
            select a.id
            from AppointmentEntity a
            where a.status = :status
              and ((a.timeType = com.ject.exchange.domain.domain.appointment.AppointmentTimeType.SCHEDULED
                    and a.scheduledAt <= :deadline)
                or (a.timeType = com.ject.exchange.domain.domain.appointment.AppointmentTimeType.NOW
                    and a.confirmedAt <= :deadline))
            order by a.id
            """)
    List<Long> findAutoCompletionCandidateIds(@Param("status") AppointmentStatus status,
                                              @Param("deadline") Instant deadline, Pageable pageable);

    // 약속 제안 자동 만료 후보(E-10-1, #261): 상태와 만료 시각 경계만 보는 스칼라 조회로 잠금 전에 쓴다 (AC-3)
    @Query("""
            select a.id
            from AppointmentEntity a
            where a.status = :status
              and a.expiresAt <= :now
            order by a.id
            """)
    List<Long> findProposalExpirationCandidateIds(@Param("status") AppointmentStatus status,
                                                   @Param("now") Instant now, Pageable pageable);

    /**
     * 회원이 노쇼로 지목된 약속 (MB-8). 상대가 [교환하지 못했어요]에서 노쇼를 고른 답만 본다.
     * 지목한 쪽을 상대로 내려 주고, 같은 약속에 답이 여러 개 있어도 노쇼 답 하나당 한 줄이다.
     */
    @Query("""
            select new com.ject.exchange.domain.domain.appointment.NoShowAppointment(
                a.id, c.userId, a.scheduledAt, a.placeName, c.answeredAt)
            from AppointmentConfirmationEntity c
            join c.appointment a
            where c.notMetReason = com.ject.exchange.domain.domain.appointment.NotMetReason.NO_SHOW
              and c.userId <> :memberId
              and (a.proposerUserId = :memberId or a.receiverUserId = :memberId)
            order by a.scheduledAt desc nulls last, a.id desc
            """)
    List<NoShowAppointment> findNoShowReportedAgainst(@Param("memberId") Long memberId);

    /**
     * 회원이 참여한 약속 중 주어진 id의 약속 (MB-8). 노쇼 지목 기록이 없어도 약속 정보를 채운다.
     */
    @Query("""
            select new com.ject.exchange.domain.domain.appointment.NoShowAppointment(
                a.id,
                case when a.proposerUserId = :memberId then a.receiverUserId else a.proposerUserId end,
                a.scheduledAt, a.placeName, null)
            from AppointmentEntity a
            where a.id in :appointmentIds
              and (a.proposerUserId = :memberId or a.receiverUserId = :memberId)
            order by a.scheduledAt desc nulls last, a.id desc
            """)
    List<NoShowAppointment> findNoShowAppointmentsByIds(@Param("memberId") Long memberId,
                                                        @Param("appointmentIds") Collection<Long> appointmentIds);
}
