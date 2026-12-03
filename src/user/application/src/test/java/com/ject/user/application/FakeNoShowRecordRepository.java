package com.ject.user.application;

import com.ject.user.application.port.NoShowRecordRepository;
import com.ject.user.domain.domain.NoShowRecord;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

class FakeNoShowRecordRepository implements NoShowRecordRepository {

    private final List<NoShowRecord> store = new ArrayList<>();
    private long sequence = 0;

    @Override
    public Optional<NoShowRecord> saveIfAbsent(NoShowRecord record) {
        if (findByMemberIdAndAppointmentId(record.getMemberId(), record.getAppointmentId()).isPresent()) {
            return Optional.empty();
        }
        NoShowRecord saved = NoShowRecord.restore(++sequence, record.getMemberId(), record.getAppointmentId(),
                record.getConfirmedAt(), record.getCanceledAt(), record.getMemo());
        store.add(saved);
        return Optional.of(saved);
    }

    /**
     * 실제 저장소처럼 저장된 줄의 상태만 바꾼다 (같은 객체를 돌려주지 않아, 상태를 옮겨 담는다).
     */
    @Override
    public void update(NoShowRecord record) {
        for (int i = 0; i < store.size(); i++) {
            if (Objects.equals(store.get(i).getId(), record.getId())) {
                store.set(i, NoShowRecord.restore(record.getId(), record.getMemberId(), record.getAppointmentId(),
                        record.getConfirmedAt(), record.getCanceledAt(), store.get(i).getMemo()));
                return;
            }
        }
        throw new IllegalStateException("저장되지 않은 노쇼 기록입니다. id=" + record.getId());
    }

    @Override
    public Optional<NoShowRecord> findByMemberIdAndAppointmentId(Long memberId, Long appointmentId) {
        return store.stream()
                .filter(record -> Objects.equals(record.getMemberId(), memberId)
                        && Objects.equals(record.getAppointmentId(), appointmentId))
                .findFirst();
    }

    @Override
    public Optional<NoShowRecord> findActive(Long memberId, Long noShowId) {
        return store.stream()
                .filter(record -> Objects.equals(record.getMemberId(), memberId)
                        && Objects.equals(record.getId(), noShowId) && record.isActive())
                .findFirst();
    }

    @Override
    public List<NoShowRecord> findAllByMemberId(Long memberId) {
        return store.stream()
                .filter(record -> Objects.equals(record.getMemberId(), memberId))
                .sorted(Comparator.comparing(NoShowRecord::getConfirmedAt).reversed())
                .toList();
    }

    @Override
    public int countActiveConfirmedSince(Long memberId, Instant since) {
        return (int) store.stream()
                .filter(record -> Objects.equals(record.getMemberId(), memberId) && record.isActive()
                        && !record.getConfirmedAt().isBefore(since))
                .count();
    }
}
