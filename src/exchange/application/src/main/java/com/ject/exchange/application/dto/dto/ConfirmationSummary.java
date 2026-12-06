package com.ject.exchange.application.dto.dto;

import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.ConfirmationAnswer;
import com.ject.exchange.domain.domain.appointment.NotMetReason;

import java.time.Duration;
import java.time.Instant;

/**
 * 조회자 기준 교환 확인 정보
 * @param askedAt 교환 확인이 열리는 시각. 열리기 전이면 null
 * @param result 결과(COMPLETED · NOT_MET). 결과 전이면 null
 * @param autoCompleted 3일 무응답 자동 완료 여부
 * @param myAnswer 조회자의 응답. 응답 전이면 null
 * @param resolvedAt 결과 시각. 결과 전이면 null
 * @param partnerNotMetReason 상대의 못 만남 사유. 상대가 해당 응답을 남기지 않았으면 null
 * @param reasonDeadlineAt 상대가 사유를 남길 수 있는 마감 시각. 교환 확인 전이면 null
 */
public record ConfirmationSummary(Instant askedAt, AppointmentStatus result, boolean autoCompleted,
                                  ConfirmationAnswer myAnswer, Instant resolvedAt,
                                  NotMetReason partnerNotMetReason, Instant reasonDeadlineAt) {

    /**
     * 기존 조회 결과 생성부는 교환 확인이 열렸다면 같은 3일 마감 규칙을 적용한다.
     */
    public ConfirmationSummary(Instant askedAt, AppointmentStatus result, boolean autoCompleted,
                               ConfirmationAnswer myAnswer, Instant resolvedAt) {
        this(askedAt, result, autoCompleted, myAnswer, resolvedAt, null,
                askedAt == null ? null : askedAt.plus(Duration.ofDays(3)));
    }
}
