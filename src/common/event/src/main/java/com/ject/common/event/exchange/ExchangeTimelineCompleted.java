package com.ject.common.event.exchange;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 교환 완료 (채팅 타임라인 전용). chat이 커밋 뒤 EXCHANGE_COMPLETED 카드를 생성하고, 같은 글이 걸린 다른 방에는
 * OTHER_EXCHANGE_COMPLETED 안내를 생성한다. 회원 완료 횟수 집계는 기존 {@link ExchangeCompleted}가 맡는다
 * (#204).
 * exchange 트랜잭션에서 커밋 뒤에 처리하도록 트랜잭션 안에서 발행한다.
 *
 * @param relatedPostIds 이 교환에 걸린 글 id (대상 글과 첨부 글, 중복 없음)
 * @param autoCompleted  자동 완료 여부 (교환했어요 응답이 아닌 완료)
 */
public record ExchangeTimelineCompleted(
        Long appointmentId,
        Long exchangeId,
        List<Long> relatedPostIds,
        boolean autoCompleted,
        Instant occurredAt
) {

    public ExchangeTimelineCompleted {
        Objects.requireNonNull(appointmentId);
        Objects.requireNonNull(exchangeId);
        Objects.requireNonNull(occurredAt);
        relatedPostIds = List.copyOf(relatedPostIds);
    }
}
