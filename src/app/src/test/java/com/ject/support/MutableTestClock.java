package com.ject.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 약속 확인이 열리는 시점을 실제 API 흐름 안에서 재현하기 위한 테스트 전용 시계다.
 */
public final class MutableTestClock extends Clock {

    private final AtomicReference<Instant> instant;
    private final ZoneId zone;

    public MutableTestClock(Instant instant, ZoneId zone) {
        this.instant = new AtomicReference<>(instant);
        this.zone = zone;
    }

    public void setInstant(Instant instant) {
        this.instant.set(instant);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableTestClock(instant(), zone);
    }

    @Override
    public Instant instant() {
        return instant.get();
    }
}
