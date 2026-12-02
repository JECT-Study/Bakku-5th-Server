package com.ject.user.infrastructure.persistence.entity;

import com.ject.common.jpa.BaseEntity;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportReason;
import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.domain.domain.ReportTargetType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "user_report")
public class ReportJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private Long reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, updatable = false, length = 20)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private ReportReason reason;

    @Column(updatable = false, length = 300)
    private String detail;

    @Column(name = "reported_member_id")
    private Long reportedMemberId;

    @Column(name = "reported_at", nullable = false, updatable = false)
    private Instant reportedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    /** 처리 결과 조치. 경고 횟수는 WARNED 행을 센다 */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ReportAction action;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(length = 300)
    private String memo;

    protected ReportJpaEntity() {
    }

    /**
     * 운영자가 신고를 처리한 결과를 반영한다. 신고 내용 자체는 바꾸지 않는다.
     */
    public void applyResolution(ReportStatus status, ReportAction action, Instant resolvedAt, String memo) {
        this.status = status;
        this.action = action;
        this.resolvedAt = resolvedAt;
        this.memo = memo;
    }

    public Report toDomain() {
        return Report.restore(id, reporterId, targetType, targetId, reason, detail, reportedMemberId, reportedAt,
                status, action, resolvedAt, memo);
    }
}
