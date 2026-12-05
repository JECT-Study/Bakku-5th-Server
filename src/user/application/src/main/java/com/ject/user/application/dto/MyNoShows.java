package com.ject.user.application.dto;

import java.time.Instant;
import java.util.List;

/**
 * 내 노쇼 기록 한 페이지 (MB-8). 상대가 쓴 못 만난 이유 설명은 본인에게 보여주지 않는다 (G-03-1).
 *
 * @param nextAppointmentId 다음 페이지를 읽을 커서. 다음 페이지가 없으면 null
 */
public record MyNoShows(List<MyNoShow> items, Long nextAppointmentId, boolean hasNext) {

    /**
     * @param noShowId   인정 기록 id. 아직 운영자가 보지 않은 건(PENDING)이면 null
     * @param scheduledAt 약속 일시. 시간을 정하지 않은 약속이면 null
     * @param status     PENDING(확인 중) · CONFIRMED(인정) · DISMISSED(기각)
     */
    public record MyNoShow(Long noShowId, Long appointmentId, Instant scheduledAt, String placeName,
                           String counterpartNickname, String status) {
    }
}
