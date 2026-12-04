package com.ject.user.application.port;

import com.ject.user.domain.domain.NoShowRecord;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 노쇼 기록 저장소 출력 포트. 구현은 infrastructure가 담당한다.
 */
public interface NoShowRecordRepository {

    /**
     * 같은 약속의 기록이 없을 때만 저장한다. 같은 요청이 동시에 와도 한 줄만 남는다 (결정 C8).
     *
     * @return 저장한 기록, 이미 그 약속의 기록이 있으면 빈 값
     */
    Optional<NoShowRecord> saveIfAbsent(NoShowRecord record);

    /**
     * 인정 취소 · 다시 인정으로 바뀐 상태를 반영한다.
     */
    void update(NoShowRecord record);

    /**
     * 같은 약속으로 남긴 기록. 취소된 기록도 함께 찾는다 (다시 인정할 수 있다).
     */
    Optional<NoShowRecord> findByMemberIdAndAppointmentId(Long memberId, Long appointmentId);

    /**
     * 취소되지 않은 기록만.
     */
    Optional<NoShowRecord> findActive(Long memberId, Long noShowId);

    /**
     * 이 회원의 모든 기록. 취소된 기록도 함께 준다 (기각으로 보여준다). 최신 인정순 (MB-8).
     */
    List<NoShowRecord> findAllByMemberId(Long memberId);

    /**
     * since 이후에 인정돼 아직 취소되지 않은 건수. 누적 이용 제한(P-05-02)에 쓴다.
     */
    int countActiveConfirmedSince(Long memberId, Instant since);
}
