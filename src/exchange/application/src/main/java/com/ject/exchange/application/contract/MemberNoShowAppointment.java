package com.ject.exchange.application.contract;

import java.time.Instant;

/**
 * 노쇼 기록 화면(MB-8)에 쓰는 약속 요약. 상대가 쓴 못 만난 이유 설명은 담지 않는다 (G-03-1).
 *
 * @param counterpartId 교환 상대. 노쇼로 지목한 쪽이다
 * @param scheduledAt   약속 일시. 시간을 정하지 않은 약속이면 null
 * @param reportedAt    상대가 노쇼로 답한 시각. 지목 기록 없이 운영자가 인정한 건이면 null
 */
public record MemberNoShowAppointment(Long appointmentId, Long counterpartId, Instant scheduledAt, String placeName,
                                      Instant reportedAt) {
}
