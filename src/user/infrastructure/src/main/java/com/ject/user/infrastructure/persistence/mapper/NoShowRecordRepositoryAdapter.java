package com.ject.user.infrastructure.persistence.mapper;

import com.ject.user.application.port.NoShowRecordRepository;
import com.ject.user.domain.domain.NoShowRecord;
import com.ject.user.domain.exception.NoShowRecordNotFoundException;
import com.ject.user.infrastructure.persistence.entity.NoShowRecordJpaEntity;
import com.ject.user.infrastructure.persistence.repository.NoShowRecordJpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class NoShowRecordRepositoryAdapter implements NoShowRecordRepository {

    private final NoShowRecordJpaRepository noShowRecordJpaRepository;

    public NoShowRecordRepositoryAdapter(NoShowRecordJpaRepository noShowRecordJpaRepository) {
        this.noShowRecordJpaRepository = noShowRecordJpaRepository;
    }

    /**
     * 같은 약속의 기록이 없을 때만 넣는다. 동시에 두 번 인정해도 유니크 인덱스로 한 줄만 남는다 (결정 C8).
     */
    @Override
    public Optional<NoShowRecord> saveIfAbsent(NoShowRecord record) {
        int inserted = noShowRecordJpaRepository.insertIfAbsent(record.getMemberId(), record.getAppointmentId(),
                record.getConfirmedAt(), record.getMemo());
        if (inserted == 0) {
            return Optional.empty();
        }
        // native INSERT는 만들어진 id를 돌려주지 않아, 방금 넣은 줄을 다시 읽는다
        return noShowRecordJpaRepository
                .findByMemberIdAndAppointmentId(record.getMemberId(), record.getAppointmentId())
                .map(NoShowRecordRepositoryAdapter::toDomain);
    }

    /**
     * 읽어 둔 엔티티의 상태만 바꾼다. 처음 인정할 때의 메모 · 등록 시각은 그대로 둔다.
     */
    @Override
    public void update(NoShowRecord record) {
        NoShowRecordJpaEntity entity = noShowRecordJpaRepository.findById(record.getId())
                .orElseThrow(() -> new NoShowRecordNotFoundException(record.getId()));
        entity.applyState(record.getConfirmedAt(), record.getCanceledAt());
    }

    @Override
    public Optional<NoShowRecord> findByMemberIdAndAppointmentId(Long memberId, Long appointmentId) {
        return noShowRecordJpaRepository.findByMemberIdAndAppointmentId(memberId, appointmentId)
                .map(NoShowRecordRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<NoShowRecord> findActive(Long memberId, Long noShowId) {
        return noShowRecordJpaRepository.findByIdAndMemberIdAndCanceledAtIsNull(noShowId, memberId)
                .map(NoShowRecordRepositoryAdapter::toDomain);
    }

    @Override
    public List<NoShowRecord> findAllByMemberId(Long memberId) {
        return noShowRecordJpaRepository.findByMemberIdOrderByConfirmedAtDescIdDesc(memberId).stream()
                .map(NoShowRecordRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public int countActiveConfirmedSince(Long memberId, Instant since) {
        return noShowRecordJpaRepository.countActiveConfirmedSince(memberId, since);
    }

    private static NoShowRecord toDomain(NoShowRecordJpaEntity entity) {
        return NoShowRecord.restore(entity.getId(), entity.getMemberId(), entity.getAppointmentId(),
                entity.getConfirmedAt(), entity.getCanceledAt(), entity.getMemo());
    }
}
