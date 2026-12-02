package com.ject.user.infrastructure.persistence.entity;

import com.ject.common.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "user_no_show")
public class NoShowRecordJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, updatable = false)
    private Long memberId;

    @Column(name = "appointment_id", nullable = false, updatable = false)
    private Long appointmentId;

    @Column(name = "confirmed_at", nullable = false)
    private Instant confirmedAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "memo", length = 300, updatable = false)
    private String memo;

    protected NoShowRecordJpaEntity() {
    }

    private NoShowRecordJpaEntity(Long memberId, Long appointmentId, Instant confirmedAt, String memo) {
        this.memberId = memberId;
        this.appointmentId = appointmentId;
        this.confirmedAt = confirmedAt;
        this.memo = memo;
    }

    public static NoShowRecordJpaEntity create(Long memberId, Long appointmentId, Instant confirmedAt, String memo) {
        return new NoShowRecordJpaEntity(memberId, appointmentId, confirmedAt, memo);
    }

    /**
     * 인정 취소 · 다시 인정으로 바뀐 상태를 반영한다. 운영자 메모는 처음 인정할 때 값만 남긴다.
     */
    public void applyState(Instant confirmedAt, Instant canceledAt) {
        this.confirmedAt = confirmedAt;
        this.canceledAt = canceledAt;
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
