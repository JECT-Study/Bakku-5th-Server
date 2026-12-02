package com.ject.user.domain.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * 운영자가 인정한 노쇼 기록 (F-04-1, H-02-2). 못 만난 이유 원본은 교환 BC에 있고, 회원은 인정한 사실만 남긴다 (결정 B9).
 * 이의 제기가 받아들여지면 인정을 취소하고 매너 지표를 되돌린다 (H-03-1).
 */
public class NoShowRecord {

    private final Long id;
    private final Long memberId;
    private final Long appointmentId;
    private Instant confirmedAt;
    private Instant canceledAt;
    private final String memo;

    private NoShowRecord(Long id, Long memberId, Long appointmentId, Instant confirmedAt, Instant canceledAt,
                         String memo) {
        this.id = id;
        this.memberId = Objects.requireNonNull(memberId);
        this.appointmentId = Objects.requireNonNull(appointmentId);
        this.confirmedAt = Objects.requireNonNull(confirmedAt);
        this.canceledAt = canceledAt;
        this.memo = memo;
    }

    public static NoShowRecord confirm(Long memberId, Long appointmentId, String memo, Instant now) {
        return new NoShowRecord(null, memberId, appointmentId, now, null, memo);
    }

    // 저장소에서 읽어온 데이터로 복원할 때 사용
    public static NoShowRecord restore(Long id, Long memberId, Long appointmentId, Instant confirmedAt,
                                       Instant canceledAt, String memo) {
        return new NoShowRecord(id, memberId, appointmentId, confirmedAt, canceledAt, memo);
    }

    /**
     * 인정된 상태인지. 취소된 기록은 매너 지표 · 누적 제한에서 세지 않는다.
     */
    public boolean isActive() {
        return canceledAt == null;
    }

    /**
     * 인정을 취소한다. 기록은 1년 보관해야 해서(P-04-06) 지우지 않고 취소 시각만 남긴다.
     *
     * @throws IllegalStateException 이미 취소된 기록
     */
    public void cancel(Instant now) {
        if (!isActive()) {
            throw new IllegalStateException("이미 취소된 노쇼 기록입니다. id=" + id);
        }
        this.canceledAt = now;
    }

    /**
     * 취소했던 기록을 다시 인정한다. 같은 약속으로 기록을 여러 줄 남기지 않는다.
     *
     * @throws IllegalStateException 취소되지 않은 기록
     */
    public void reconfirm(Instant now) {
        if (isActive()) {
            throw new IllegalStateException("이미 인정된 노쇼 기록입니다. id=" + id);
        }
        this.canceledAt = null;
        this.confirmedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public String getMemo() {
        return memo;
    }
}
